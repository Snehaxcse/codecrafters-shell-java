import java.io.File;
import java.util.Scanner;
import java.util.Set;
import java.util.HashSet;
import java.util.Arrays;

public class Main {

    private static final Set<String> BUILTINS =
            new HashSet<String>(
                    Arrays.asList("echo", "exit", "type")
            );

    public static void main(String[] args) {

        Scanner scanner = new Scanner(System.in);

        while (true) {

            System.out.print("$ ");

            String input = scanner.nextLine();

            if (input.trim().isEmpty()) {
                continue;
            }

            String[] parts = input.split(" ", 2);
            String command = parts[0];

            switch (command) {

                case "echo":
                    if (parts.length > 1) {
                        System.out.println(parts[1]);
                    } else {
                        System.out.println();
                    }
                    break;

                case "exit":
                    System.exit(0);
                    break;

                case "type":
                    if (parts.length > 1) {
                        handleType(parts[1]);
                    }
                    break;

                default:
                    System.out.println(command + ": command not found");
            }
        }
    }

    private static void handleType(String cmd) {

        if (BUILTINS.contains(cmd)) {
            System.out.println(cmd + " is a shell builtin");
            return;
        }

        String path = System.getenv("PATH");

        if (path != null) {

            String[] directories = path.split(
                    java.util.regex.Pattern.quote(
                            File.pathSeparator
                    )
            );

            for (String dir : directories) {

                File file = new File(dir, cmd);

                if (file.exists()
                        && file.isFile()
                        && file.canExecute()) {

                    System.out.println(
                            cmd + " is " +
                            file.getAbsolutePath()
                    );
                    return;
                }
            }
        }

        System.out.println(cmd + ": not found");
    }
}
