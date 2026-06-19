import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.*;






public class Main {


    private static class Job {
    int id;
    Process process;
    String command;


    Job(int id, Process process, String command) {
        this.id = id;
        this.process = process;
        this.command = command;
    }
}
    private static int nextJobId = 1;
    private static final List<Job> jobs = new ArrayList<>();


    private static final Set<String> BUILTINS =
            new HashSet<String>(
                    Arrays.asList("echo", "exit", "type", "pwd", "cd", "jobs")
            );


    private static File currentDirectory =
            new File(System.getProperty("user.dir"));


    public static void main(String[] args) {


        Scanner scanner = new Scanner(System.in);


        while (true) {


            reapCompletedJobs();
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
            boolean background = false;


if (parts.length > 0 &&
        parts[parts.length - 1].equals("&")) {


    background = true;


    parts = Arrays.copyOf(
            parts,
            parts.length - 1
    );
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
            if (input.contains("|")) {
    runPipeline(input);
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


    int n = jobs.size();


    List<Job> jobsToRemove = new ArrayList<>();


    for (int i = 0; i < n; i++) {


        Job job = jobs.get(i);


        char marker = ' ';


        if (i == n - 1) {
            marker = '+';
        } else if (i == n - 2) {
            marker = '-';
        }


        if (job.process.isAlive()) {


            System.out.printf(
                    "[%d]%c  Running                 %s%n",
                    job.id,
                    marker,
                    job.command
            );


        } else {


            String doneCommand = job.command;


            if (doneCommand.endsWith(" &")) {
                doneCommand =
                        doneCommand.substring(
                                0,
                                doneCommand.length() - 2
                        );
            }


            System.out.printf(
                    "[%d]%c  Done                    %s%n",
                    job.id,
                    marker,
                    doneCommand
            );


            jobsToRemove.add(job);
        }
    }


    jobs.removeAll(jobsToRemove);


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
        appendError,
        background
);
            }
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
        boolean appendError,
        boolean background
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


        if (redirectFile == null && errorRedirectFile == null) {
    pb.inheritIO();
}


        Process process = pb.start();


if (background) {


    int jobId = getNextJobId();


System.out.println(
        "[" + jobId + "] "
                + process.pid()
);


jobs.add(
        new Job(
                jobId,
                process,
                String.join(" ", commandParts) + " &"
        )
);


} else {


    process.waitFor();
}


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


private static void reapCompletedJobs() {


    List<Job> jobsToRemove = new ArrayList<>();


    int n = jobs.size();


    for (int i = 0; i < n; i++) {


        Job job = jobs.get(i);


        if (job.process.isAlive()) {
            continue;
        }


        char marker = ' ';


        if (i == n - 1) {
            marker = '+';
        } else if (i == n - 2) {
            marker = '-';
        }


        String doneCommand = job.command;


        if (doneCommand.endsWith(" &")) {
            doneCommand =
                    doneCommand.substring(
                            0,
                            doneCommand.length() - 2
                    );
        }


        System.out.printf(
                "[%d]%c  Done                    %s%n",
                job.id,
                marker,
                doneCommand
        );


        jobsToRemove.add(job);
    }


    jobs.removeAll(jobsToRemove);
}


private static int getNextJobId() {


    if (jobs.isEmpty()) {
        return 1;
    }


    int maxId = 0;


    for (Job job : jobs) {
        maxId = Math.max(maxId, job.id);
    }


    return maxId + 1;
}


private static void runPipeline(String input) {


    try {


        String[] commands = input.split("\\|");


        // Builtin | External
        if (commands.length == 2) {


            String[] left =
                    parseCommand(commands[0].trim());


            String[] right =
                    parseCommand(commands[1].trim());


            boolean leftBuiltin =
                    BUILTINS.contains(left[0]);


            boolean rightBuiltin =
                    BUILTINS.contains(right[0]);


            if (leftBuiltin && !rightBuiltin) {


                String data =
                        executeBuiltinForPipe(left);


                ProcessBuilder pb =
                        new ProcessBuilder(
                                Arrays.asList(right)
                        );


                pb.directory(currentDirectory);


                Process process =
                        pb.start();


                process.getOutputStream()
                        .write(data.getBytes());


                process.getOutputStream()
                        .close();


                process.getInputStream()
                        .transferTo(System.out);


                process.waitFor();


                return;
            }


            // External | Builtin
            if (!leftBuiltin && rightBuiltin) {


                System.out.print(
                        executeBuiltinForPipe(right)
                );


                return;
            }


            // Builtin | Builtin
            if (leftBuiltin && rightBuiltin) {


                System.out.print(
                        executeBuiltinForPipe(right)
                );


                return;
            }
        }


        List<ProcessBuilder> builders =
                new ArrayList<>();


        for (String cmd : commands) {


            String[] parts =
                    parseCommand(cmd.trim());


            ProcessBuilder pb =
                    new ProcessBuilder(
                            Arrays.asList(parts)
                    );


            pb.directory(currentDirectory);


            pb.redirectError(
                    ProcessBuilder.Redirect.INHERIT
            );


            builders.add(pb);
        }


        List<Process> processes =
                ProcessBuilder.startPipeline(
                        builders
                );


        Process last =
                processes.get(
                        processes.size() - 1
                );


        last.getInputStream()
                .transferTo(System.out);


        last.waitFor();


    } catch (Exception e) {


        e.printStackTrace();
    }
}
private static boolean isBuiltin(String cmd) {
    return BUILTINS.contains(cmd);
}
private static String executeBuiltinForPipe(String[] parts) {


    String command = parts[0];


    switch (command) {


        case "echo":


            StringBuilder sb = new StringBuilder();


            for (int i = 1; i < parts.length; i++) {


                if (i > 1) {
                    sb.append(" ");
                }


                sb.append(parts[i]);
            }


            return sb.toString() + "\n";


        case "type":


            if (parts.length < 2) {
                return "";
            }


            String cmd = parts[1];


            if (BUILTINS.contains(cmd)) {
                return cmd + " is a shell builtin\n";
            }


            File executable = findExecutable(cmd);


            if (executable != null) {
                return cmd + " is "
                        + executable.getAbsolutePath()
                        + "\n";
            }


            return cmd + ": not found\n";


        default:
            return "";
    }
}




}
