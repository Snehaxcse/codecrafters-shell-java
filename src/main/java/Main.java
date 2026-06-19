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
                        String target = parts[1];


                        if (BUILTINS.contains(target)) {
                            System.out.println(target + " is a shell builtin");
                        } else {
                            System.out.println(target + ": not found");
                        }
                    }
                    break;


                default:
                    System.out.println(command + ": command not found");
            }
        }
    }
}
