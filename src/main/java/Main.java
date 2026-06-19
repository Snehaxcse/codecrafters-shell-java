import java.io.File;
import java.util.Scanner;
import java.util.Set;
import java.util.HashSet;
import java.util.Arrays;


public class Main {


    private static final Set<String> BUILTINS =
            new HashSet<String>(
                    Arrays.asList("echo", "exit", "type", "pwd", "cd")
            );


    private static File currentDirectory =
            new File(System.getProperty("user.dir"));


    public static void main(String[] args) {


        Scanner scanner = new Scanner(System.in);


        while (true) {


            System.out.print("$ ");


            String input = scanner.nextLine();


            if (input.trim().isEmpty()) {
                continue;
            }


            String[] parts = input.split("\\s+");
            String command = parts[0];


            switch (command) {


                case "echo":
                    if (input.length() > 5) {
                        System.out.println(input.substring(5));
                    } else {
                        System.out.println();
                    }
                    break;


                case "exit":
                    System.exit(0);
                    break;


                case "pwd":
                    System.out.println(
                            currentDirectory.getAbsolutePath()
                    );
                    break;


                case "cd":
                    if (parts.length > 1) {
                        changeDirectory(parts[1]);
                    }
                    break;


                case "type":
                    if (parts.length > 1) {
                        handleType(parts[1]);
                    }
                    break;


                default:
                    runExternal(parts, command);
            }
        }
    }


    private static void changeDirectory(String path) {


    File target;


    if (path.equals("~")) {


        String home = System.getenv("HOME");


        if (home == null) {
            System.out.println(
                    "cd: " + path +
                    ": No such file or directory"
            );
            return;
        }


        target = new File(home);


    } else if (path.startsWith("/")) {


        target = new File(path);


    } else {


        target = new File(currentDirectory, path);
    }


    try {


        target = target.getCanonicalFile();


        if (target.exists() && target.isDirectory()) {


            currentDirectory = target;


        } else {


            System.out.println(
                    "cd: " + path +
                    ": No such file or directory"
            );
        }


    } catch (Exception e) {


        System.out.println(
                "cd: " + path +
                ": No such file or directory"
        );
    }
}


    private static void handleType(String cmd) {


        if (BUILTINS.contains(cmd)) {
            System.out.println(cmd + " is a shell builtin");
            return;
        }


        File executable = findExecutable(cmd);


        if (executable != null) {
            System.out.println(
                    cmd + " is " +
                    executable.getAbsolutePath()
            );
        } else {
            System.out.println(cmd + ": not found");
        }
    }


    private static File findExecutable(String command) {


        String path = System.getenv("PATH");


        if (path == null) {
            return null;
        }


        String[] directories =
                path.split(
                        java.util.regex.Pattern.quote(
                                File.pathSeparator
                        )
                );


        for (String dir : directories) {


            File file = new File(dir, command);


            if (file.exists()
                    && file.isFile()
                    && file.canExecute()) {


                return file;
            }
        }


        return null;
    }


    private static void runExternal(
            String[] commandParts,
            String command
    ) {


        File executable = findExecutable(command);


        if (executable == null) {
            System.out.println(
                    command + ": command not found"
            );
            return;
        }


        try {


            ProcessBuilder pb =
                    new ProcessBuilder(commandParts);


            pb.directory(currentDirectory);


            pb.inheritIO();


            Process process = pb.start();


            process.waitFor();


        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
