import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
 
 
public class Main {
 
 
    private static final Set<String> BUILTINS =
            new HashSet<String>(
                    Arrays.asList("echo", "exit", "type", "pwd", "cd", "jobs")
            );
 
 
    private static File currentDirectory =
            new File(System.getProperty("user.dir"));
 
    private static final AtomicInteger jobCounter = new AtomicInteger(0);
 
    private static final List<Job> jobList = new ArrayList<>();
 
    private static class Job {
        int number;
        long pid;
        String command;
        String status;
        Process process;
 
        Job(int number, long pid, String command, Process process) {
            this.number = number;
            this.pid = pid;
            this.command = command;
            this.status = "Running";
            this.process = process;
        }
 
        boolean isRunning() {
            return process.isAlive();
        }
    }
 
 
    public static void main(String[] args) {
 
 
        Scanner scanner = new Scanner(System.in);
 
 
        while (true) {
 
 
            System.out.print("$ ");
 
 
            String input = scanner.nextLine();
 
 
            if (input.trim().isEmpty()) {
                continue;
            }
 
 
            String redirectFile = null;
            String errorRedirectFile = null;
            boolean appendOutput = false;
            boolean appendError = false;
 
 
            String[] parts = parseCommand(input);
 
            // Check for background job operator
            boolean runInBackground = false;
            if (parts.length > 0 && parts[parts.length - 1].equals("&")) {
                runInBackground = true;
                String[] newParts = new String[parts.length - 1];
                System.arraycopy(parts, 0, newParts, 0, parts.length - 1);
                parts = newParts;
            }
 
 
            for (int i = 0; i < parts.length - 1; i++) {
 
 
                if (parts[i].equals(">") || parts[i].equals("1>")) {
 
 
                    redirectFile = parts[i + 1];
                    appendOutput = false;
 
 
                    String[] newParts = new String[i];
                    System.arraycopy(parts, 0, newParts, 0, i);
 
 
                    parts = newParts;
                    break;
                }
 
 
                if (parts[i].equals(">>") || parts[i].equals("1>>")) {
 
 
                    redirectFile = parts[i + 1];
                    appendOutput = true;
 
 
                    String[] newParts = new String[i];
                    System.arraycopy(parts, 0, newParts, 0, i);
 
 
                    parts = newParts;
                    break;
                }
                if (parts[i].equals("2>>")) {
 
 
                    errorRedirectFile = parts[i + 1];
                    appendError = true;
 
 
                    String[] newParts = new String[i];
                    System.arraycopy(parts, 0, newParts, 0, i);
 
 
                    parts = newParts;
                    break;
                }
 
 
                if (parts[i].equals("2>")) {
 
 
                    errorRedirectFile = parts[i + 1];
                    appendError = false;
 
 
                    String[] newParts = new String[i];
                    System.arraycopy(parts, 0, newParts, 0, i);
 
 
                    parts = newParts;
                    break;
                }
            }
 
 
            if (errorRedirectFile != null) {
                ensureFileExists(errorRedirectFile);
            }
 
 
            if (parts.length == 0) {
                continue;
            }
 
 
            String command = parts[0];
 
 
            if (runInBackground) {
                runBackground(parts, command);
                continue;
            }
 
 
            switch (command) {
 
 
                case "echo":
 
 
                    StringBuilder output = new StringBuilder();
 
 
                    for (int i = 1; i < parts.length; i++) {
 
 
                        if (i > 1) {
                            output.append(" ");
                        }
 
 
                        output.append(parts[i]);
                    }
 
 
                    writeOutput(
                            output.toString(),
                            redirectFile,
                            appendOutput
                    );
                    break;
 
 
                case "exit":
                    System.exit(0);
                    break;
 
 
                case "jobs":
                    for (Job job : jobList) {
                        if (job.isRunning()) {
                            String marker = "+";
                            String statusField = String.format("%-24s", job.status);
                            System.out.println("[" + job.number + "]" + marker + "  " + statusField + job.command + " &");
                        }
                    }
                    break;
 
 
                case "pwd":
 
 
                    writeOutput(
                            currentDirectory.getAbsolutePath(),
                            redirectFile,
                            appendOutput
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
 
 
                    runExternal(
                            parts,
                            command,
                            redirectFile,
                            errorRedirectFile,
                            appendOutput,
                            appendError
                    );
            }
        }
    }
 
 
    private static void runBackground(String[] commandParts, String command) {
 
        File executable = findExecutable(command);
 
        if (executable == null) {
            System.out.println(command + ": command not found");
            return;
        }
 
        try {
            ProcessBuilder pb = new ProcessBuilder(Arrays.asList(commandParts));
            pb.directory(currentDirectory);
            pb.inheritIO();
 
            Process process = pb.start();
 
            int jobNumber = jobCounter.incrementAndGet();
            long pid = process.pid();
 
            // Build original command string for display
            String commandStr = String.join(" ", commandParts);
 
            Job job = new Job(jobNumber, pid, commandStr, process);
            jobList.add(job);
 
            System.out.println("[" + jobNumber + "] " + pid);
 
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
 
 
    private static String[] parseCommand(String input) {
 
 
        List<String> tokens = new ArrayList<>();
 
 
        StringBuilder current = new StringBuilder();
 
 
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
 
 
        for (int i = 0; i < input.length(); i++) {
 
 
            char c = input.charAt(i);
 
 
            if (inDoubleQuotes) {
 
 
                if (c == '\\' && i + 1 < input.length()) {
 
 
                    char next = input.charAt(i + 1);
 
 
                    if (next == '"' || next == '\\') {
                        current.append(next);
                        i++;
                        continue;
                    }
 
 
                    current.append('\\');
                    continue;
                }
 
 
                if (c == '"') {
                    inDoubleQuotes = false;
                    continue;
                }
 
 
                current.append(c);
                continue;
            }
 
 
            if (inSingleQuotes) {
 
 
                if (c == '\'') {
                    inSingleQuotes = false;
                    continue;
                }
 
 
                current.append(c);
                continue;
            }
 
 
            if (c == '\\') {
 
 
                if (i + 1 < input.length()) {
                    current.append(input.charAt(i + 1));
                    i++;
                }
 
 
                continue;
            }
 
 
            if (c == '\'') {
                inSingleQuotes = true;
                continue;
            }
 
 
            if (c == '"') {
                inDoubleQuotes = true;
                continue;
            }
 
 
            if (Character.isWhitespace(c)) {
 
 
                if (current.length() > 0) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
 
 
                continue;
            }
 
 
            current.append(c);
        }
 
 
        if (current.length() > 0) {
            tokens.add(current.toString());
        }
 
 
        return tokens.toArray(new String[0]);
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
            String command,
            String redirectFile,
            String errorRedirectFile,
            boolean appendOutput,
            boolean appendError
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
                    new ProcessBuilder(
                            Arrays.asList(commandParts)
                    );
 
 
            pb.directory(currentDirectory);
 
 
            if (redirectFile != null) {
 
 
                if (appendOutput) {
 
 
                    pb.redirectOutput(
                            ProcessBuilder.Redirect.appendTo(
                                    new File(redirectFile)
                            )
                    );
 
 
                } else {
 
 
                    pb.redirectOutput(
                            new File(redirectFile)
                    );
                }
 
 
                pb.redirectError(
                        ProcessBuilder.Redirect.INHERIT
                );
 
 
            } else if (errorRedirectFile != null) {
 
 
                if (appendError) {
 
 
                    pb.redirectError(
                            ProcessBuilder.Redirect.appendTo(
                                    new File(errorRedirectFile)
                            )
                    );
 
 
                } else {
 
 
                    pb.redirectError(
                            new File(errorRedirectFile)
                    );
                }
 
 
                pb.redirectOutput(
                        ProcessBuilder.Redirect.INHERIT
                );
 
 
            } else {
 
 
                pb.inheritIO();
            }
 
 
            Process process = pb.start();
 
 
            process.waitFor();
 
 
        } catch (Exception e) {
 
 
            e.printStackTrace();
        }
    }
 
 
    private static void ensureFileExists(String fileName) {
 
 
        if (fileName == null) {
            return;
        }
 
 
        try {
            new FileOutputStream(fileName, true).close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
 
 
    private static void writeOutput(
            String content,
            String redirectFile,
            boolean append
    ) {
 
 
        if (redirectFile == null) {
 
 
            System.out.println(content);
            return;
        }
 
 
        try {
 
 
            PrintStream ps =
                    new PrintStream(
                            new FileOutputStream(
                                    redirectFile,
                                    append
                            )
                    );
 
 
            ps.println(content);
            ps.close();
 
 
        } catch (Exception e) {
 
 
            e.printStackTrace();
        }
    }
}
