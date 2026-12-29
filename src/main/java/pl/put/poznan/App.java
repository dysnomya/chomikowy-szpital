package pl.put.poznan;

import com.datastax.oss.driver.api.core.CqlSession;
import org.jline.reader.*;
import org.jline.reader.impl.completer.StringsCompleter;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;

import java.net.InetSocketAddress;

public class App {

    @Command(name = "", subcommands = {Keyspaces.class, Cql.class, CommandLine.HelpCommand.class})
    static class Root {}

    @Command(name = "keyspaces", description = "List keyspaces")
    static class Keyspaces implements Runnable {
        final CqlSession session;
        Keyspaces(CqlSession session) { this.session = session; }

        public void run() {
            session.execute("SELECT keyspace_name FROM system_schema.keyspaces")
                    .forEach(row -> System.out.println(row.getString(0)));
        }
    }

    @Command(name = "cql", description = "Run CQL, e.g. cql \"SELECT * FROM system.local\"")
    static class Cql implements Runnable {
        final CqlSession session;
        Cql(CqlSession session) { this.session = session; }

        @Parameters(arity = "1")
        String query;

        public void run() {
            session.execute(query)
                    .forEach(row -> System.out.println(row.getFormattedContents()));
        }
    }

    public static void main(String[] args) {
        try (CqlSession session = CqlSession.builder()
                .addContactPoint(new InetSocketAddress("127.0.0.1", 9042))
                .withLocalDatacenter("datacenter1")
                .build()) {

            // lets picocli pass the shared session to each command
            CommandLine.IFactory factory = new CommandLine.IFactory() {
                public <K> K create(Class<K> cls) throws Exception {
                    if (cls == Keyspaces.class) return cls.cast(new Keyspaces(session));
                    if (cls == Cql.class) return cls.cast(new Cql(session));
                    return CommandLine.defaultFactory().create(cls);
                }
            };
            CommandLine cmd = new CommandLine(new Root(), factory);

            LineReader reader = LineReaderBuilder.builder()
                    .completer(new StringsCompleter("keyspaces", "cql", "help", "exit"))
                    .build();

            while (true) {
                try {
                    reader.readLine("szpital> ");
                    var words = reader.getParsedLine().words()
                            .stream().filter(w -> !w.isEmpty()).toArray(String[]::new);
                    if (words.length == 0) continue;
                    if (words[0].equals("exit")) break;
                    cmd.execute(words);
                } catch (UserInterruptException e) {
                    // Ctrl+C: drop the current line
                } catch (EndOfFileException e) {
                    break; // Ctrl+D
                }
            }
        }
    }
}