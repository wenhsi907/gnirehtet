/*
 * Copyright (C) 2017 Genymobile
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.genymobile.gnirehtet;

import com.genymobile.gnirehtet.relay.CommandExecutionException;
import com.genymobile.gnirehtet.relay.Log;
import com.genymobile.gnirehtet.relay.Relay;

import java.io.File;
import java.io.IOException;
import java.net.BindException;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Scanner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Main {
    private static final String TAG = "Gnirehtet";
    private static final String NL = System.lineSeparator();
    private static final String CLIENT_PACKAGE = "com.github.wenhsi907.gnirehtet";
    private static final String CLIENT_ACTIVITY = CLIENT_PACKAGE + "/com.genymobile.gnirehtet.GnirehtetActivity";
    private static final String REQUIRED_APK_VERSION_CODE = "12";

    private Main() {
        // not instantiable
    }

    static String getAdbPath() {
        String adb = System.getenv("ADB");
        return adb != null ? adb : "adb";
    }

    private static String getApkPath() throws IOException {
        String override = System.getenv("GNIREHTET_APK");
        File apk;
        try {
            File jar = new File(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            apk = override != null ? new File(override) : new File(jar.getCanonicalFile().getParentFile(), "gnirehtet.apk");
        } catch (URISyntaxException e) {
            throw new IOException("Cannot locate gnirehtet.jar", e);
        }
        if (!apk.isFile()) {
            throw new IOException("Missing APK at " + apk + ". Set GNIREHTET_APK or extract the full archive.");
        }
        return apk.getAbsolutePath();
    }

    enum Command {
        INSTALL("install", CommandLineArguments.PARAM_SERIAL) {
            @Override
            String getDescription() {
                return "Install the client on the Android device and exit.\n"
                        + "If several devices are connected via adb, then serial must be\n"
                        + "specified.";
            }

            @Override
            void execute(CommandLineArguments args) throws Exception {
                cmdInstall(args.getSerial());
            }
        },
        UNINSTALL("uninstall", CommandLineArguments.PARAM_SERIAL) {
            @Override
            String getDescription() {
                return "Uninstall the client from the Android device and exit.\n"
                        + "If several devices are connected via adb, then serial must be\n"
                        + "specified.";
            }

            @Override
            void execute(CommandLineArguments args) throws Exception {
                cmdUninstall(args.getSerial());
            }
        },
        REINSTALL("reinstall", CommandLineArguments.PARAM_SERIAL) {
            @Override
            String getDescription() {
                return "Uninstall then install.";
            }

            @Override
            void execute(CommandLineArguments args) throws Exception {
                cmdReinstall(args.getSerial());
            }
        },
        RUN("run", CommandLineArguments.PARAM_SERIAL | CommandLineArguments.PARAM_DNS_SERVER | CommandLineArguments.PARAM_ROUTES
                | CommandLineArguments.PARAM_PORT
                | CommandLineArguments.PARAM_INHERIT_NETWORK
                | CommandLineArguments.PARAM_STOP_ON_DISCONNECT) {
            @Override
            String getDescription() {
                return "Enable reverse tethering for exactly one device:\n"
                        + "  - install the client if necessary;\n"
                        + "  - start the client;\n"
                        + "  - start the relay server;\n"
                        + "  - on Ctrl+C, stop both the relay server and the client.";
            }

            @Override
            void execute(CommandLineArguments args) throws Exception {
                cmdRun(args);
            }
        },
        AUTORUN("autorun", CommandLineArguments.PARAM_DNS_SERVER | CommandLineArguments.PARAM_ROUTES | CommandLineArguments.PARAM_PORT
                | CommandLineArguments.PARAM_INHERIT_NETWORK
                | CommandLineArguments.PARAM_STOP_ON_DISCONNECT) {
            @Override
            String getDescription() {
                return "Enable reverse tethering for all devices:\n"
                        + "  - monitor devices and start clients (autostart);\n"
                        + "  - start the relay server.";
            }

            @Override
            void execute(CommandLineArguments args) throws Exception {
                cmdAutorun(args);
            }
        },
        START("start", CommandLineArguments.PARAM_SERIAL | CommandLineArguments.PARAM_DNS_SERVER | CommandLineArguments.PARAM_ROUTES
                | CommandLineArguments.PARAM_PORT
                | CommandLineArguments.PARAM_INHERIT_NETWORK
                | CommandLineArguments.PARAM_STOP_ON_DISCONNECT) {
            @Override
            String getDescription() {
                return "Start a client on the Android device and exit.\n"
                        + "If several devices are connected via adb, then serial must be\n"
                        + "specified.\n"
                        + "If -d is given, then make the Android device use the specified\n"
                        + "DNS server(s). Otherwise, use 8.8.8.8 (Google public DNS).\n"
                        + "If -r is given, then only reverse tether the specified routes.\n"
                        + "If -p is given, then make the relay server listen on the specified\n"
                        + "port. Otherwise, use port 31416.\n"
                        + "Otherwise, use 0.0.0.0/0 (redirect the whole traffic).\n"
                        + "If the client is already started, then do nothing, and ignore\n"
                        + "the other parameters.\n"
                        + "10.0.2.2 is mapped to the host 'localhost'.";
            }

            @Override
            void execute(CommandLineArguments args) throws Exception {
                cmdStart(args.getSerial(), args);
            }
        },
        AUTOSTART("autostart", CommandLineArguments.PARAM_DNS_SERVER | CommandLineArguments.PARAM_ROUTES | CommandLineArguments.PARAM_PORT
                | CommandLineArguments.PARAM_INHERIT_NETWORK
                | CommandLineArguments.PARAM_STOP_ON_DISCONNECT) {
            @Override
            String getDescription() {
                return "Listen for device connexions and start a client on every detected\n"
                        + "device.\n"
                        + "Accept the same parameters as the start command (excluding the\n"
                        + "serial, which will be taken from the detected device).";
            }

            @Override
            void execute(CommandLineArguments args) throws Exception {
                cmdAutostart(args);
            }
        },
        STOP("stop", CommandLineArguments.PARAM_SERIAL) {
            @Override
            String getDescription() {
                return "Stop the client on the Android device and exit.\n"
                        + "If several devices are connected via adb, then serial must be\n"
                        + "specified.";
            }

            @Override
            void execute(CommandLineArguments args) throws Exception {
                cmdStop(args.getSerial());
            }
        },
        RESTART("restart", CommandLineArguments.PARAM_SERIAL | CommandLineArguments.PARAM_DNS_SERVER | CommandLineArguments.PARAM_ROUTES
                | CommandLineArguments.PARAM_PORT
                | CommandLineArguments.PARAM_INHERIT_NETWORK
                | CommandLineArguments.PARAM_STOP_ON_DISCONNECT) {
            @Override
            String getDescription() {
                return "Stop then start.";
            }

            @Override
            void execute(CommandLineArguments args) throws Exception {
                cmdStop(args.getSerial());
                cmdStart(args.getSerial(), args);
            }
        },
        TUNNEL("tunnel", CommandLineArguments.PARAM_SERIAL | CommandLineArguments.PARAM_PORT) {
            @Override
            String getDescription() {
                return "Set up the 'adb reverse' tunnel.\n"
                        + "If a device is unplugged then plugged back while gnirehtet is\n"
                        + "active, resetting the tunnel is sufficient to get the\n"
                        + "connection back.";
            }

            @Override
            void execute(CommandLineArguments args) throws Exception {
                cmdTunnel(args.getSerial(), args.getPort());
            }
        },
        RELAY("relay", CommandLineArguments.PARAM_PORT) {
            @Override
            String getDescription() {
                return "Start the relay server in the current terminal.";
            }

            @Override
            void execute(CommandLineArguments args) throws Exception {
                cmdRelay(args.getPort());
            }
        };

        private String command;
        private int acceptedParameters;

        Command(String command, int acceptedParameters) {
            this.command = command;
            this.acceptedParameters = acceptedParameters;
        }

        abstract String getDescription();

        abstract void execute(CommandLineArguments args) throws Exception;
    }

    private static void cmdInstall(String serial) throws InterruptedException, IOException, CommandExecutionException {
        Log.i(TAG, "Installing gnirehtet client...");
        execAdb(serial, "install", "-r", getApkPath());
    }

    private static void cmdUninstall(String serial) throws InterruptedException, IOException, CommandExecutionException {
        Log.i(TAG, "Uninstalling gnirehtet client...");
        execAdb(serial, "uninstall", CLIENT_PACKAGE);
    }

    private static void cmdReinstall(String serial) throws InterruptedException, IOException, CommandExecutionException {
        getApkPath(); // Check the replacement before uninstalling.
        cmdUninstall(serial);
        cmdInstall(serial);
    }

    private static Relay bindRelay(int port) throws IOException {
        try {
            return new Relay(port);
        } catch (BindException e) {
            throw new IOException("Cannot bind port " + port
                    + ". Use start for your existing relay or choose another port with -p.", e);
        }
    }

    private static String selectedSerial(CommandLineArguments args) throws IOException, InterruptedException {
        if (args.getSerial() != null) {
            return args.getSerial();
        }
        Process process = new ProcessBuilder(getAdbPath(), "get-serialno").redirectError(ProcessBuilder.Redirect.INHERIT).start();
        try (Scanner scanner = new Scanner(process.getInputStream())) {
            String serial = scanner.hasNext() ? scanner.next() : "";
            if (serial.isEmpty() || "unknown".equals(serial) || scanner.hasNext() || process.waitFor() != 0) {
                throw new IOException("Connect one authorized device or specify a serial for run.");
            }
            return serial;
        }
    }

    private static void cmdRun(CommandLineArguments args) throws Exception {
        Relay relay = bindRelay(args.getPort());
        String serial = selectedSerial(args);
        cmdStart(serial, args);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                cmdStop(serial);
            } catch (Exception e) {
                Log.e(TAG, "Cannot stop client", e);
            }
        }));

        AdbMonitor monitor = new AdbMonitor(device -> {
            if (serial.equals(device)) {
                try {
                    Log.i(TAG, "Restoring tunnel for " + serial);
                    cmdStart(serial, args);
                } catch (Exception e) {
                    Log.e(TAG, "Cannot restore tunnel", e);
                }
            }
        });
        monitor.markConnected(serial);
        Thread watcher = new Thread(monitor::monitor, "adb-reconnect");
        watcher.setDaemon(true);
        watcher.start();
        relay.run();
    }

    private static void cmdAutorun(CommandLineArguments args) throws IOException {
        Relay relay = bindRelay(args.getPort());
        Thread watcher = new Thread(() -> cmdAutostart(args), "adb-autostart");
        watcher.setDaemon(true);
        watcher.start();
        relay.run();
    }

    @SuppressWarnings("checkstyle:MagicNumber")
    private static void cmdStart(String serial, CommandLineArguments args) throws InterruptedException, IOException,
            CommandExecutionException {
        String dnsServers = args.getDnsServers();
        String routes = args.getRoutes();
        int port = args.getPort();
        if (mustInstallClient(serial)) {
            cmdInstall(serial);
            // wait a bit after the app is installed so that intent actions are correctly registered
            Thread.sleep(500); // ms
        }

        Log.i(TAG, "Starting client...");
        cmdTunnel(serial, port);

        List<String> cmd = new ArrayList<>();
        Collections.addAll(cmd, "shell", "am", "start", "-a", "com.genymobile.gnirehtet.START", "-n",
                CLIENT_ACTIVITY);
        if (dnsServers != null) {
            Collections.addAll(cmd, "--esa", "dnsServers", dnsServers);
        }
        if (routes != null) {
            Collections.addAll(cmd, "--esa", "routes", routes);
        }
        if (args.shouldInheritNetwork()) {
            Collections.addAll(cmd, "--ez", "inheritNetwork", "true");
        }
        if (args.shouldStopOnDisconnect()) {
            Collections.addAll(cmd, "--ez", "stopOnDisconnect", "true");
        }
        execAdb(serial, cmd);
    }

    private static void cmdAutostart(CommandLineArguments args) {
        AdbMonitor adbMonitor = new AdbMonitor(serial -> new Thread(() -> {
            try {
                cmdStart(serial, args);
            } catch (Exception e) {
                Log.e(TAG, "Cannot start client", e);
            }
        }).start());
        adbMonitor.monitor();
    }

    private static void cmdStop(String serial) throws InterruptedException, IOException, CommandExecutionException {
        Log.i(TAG, "Stopping client...");
        execAdb(serial, "shell", "am", "start", "-a", "com.genymobile.gnirehtet.STOP", "-n",
                CLIENT_ACTIVITY);
    }

    private static void cmdTunnel(String serial, int port) throws InterruptedException, IOException, CommandExecutionException {
        execAdb(serial, "reverse", "localabstract:gnirehtet", "tcp:" + port);
    }

    private static void cmdRelay(int port) throws IOException {
        Log.i(TAG, "Starting relay server on port " + port + "...");
        bindRelay(port).run();
    }

    private static void execAdb(String serial, String... adbArgs) throws InterruptedException, IOException, CommandExecutionException {
        execSync(createAdbCommand(serial, adbArgs));
    }

    private static List<String> createAdbCommand(String serial, String... adbArgs) {
        List<String> command = new ArrayList<>();
        command.add(getAdbPath());
        if (serial != null) {
            command.add("-s");
            command.add(serial);
        }
        Collections.addAll(command, adbArgs);
        return command;
    }

    private static void execAdb(String serial, List<String> adbArgList) throws InterruptedException, IOException, CommandExecutionException {
        String[] adbArgs = adbArgList.toArray(new String[adbArgList.size()]);
        execAdb(serial, adbArgs);
    }

    private static void execSync(List<String> command) throws InterruptedException, IOException, CommandExecutionException {
        Log.d(TAG, "Execute: " + command);
        ProcessBuilder processBuilder = new ProcessBuilder(command);
        processBuilder.redirectOutput(ProcessBuilder.Redirect.INHERIT).redirectError(ProcessBuilder.Redirect.INHERIT);
        Process process = processBuilder.start();
        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new CommandExecutionException(command, exitCode);
        }
    }

    private static boolean mustInstallClient(String serial) throws InterruptedException, IOException, CommandExecutionException {
        Log.i(TAG, "Checking gnirehtet client...");
        List<String> command = createAdbCommand(serial, "shell", "dumpsys", "package", CLIENT_PACKAGE);
        Log.d(TAG, "Execute: " + command);
        Process process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        boolean install = true;
        try (Scanner scanner = new Scanner(process.getInputStream())) {
            // read the versionCode of the installed package
            Pattern pattern = Pattern.compile("^    versionCode=(\\p{Digit}+).*");
            while (scanner.hasNextLine()) {
                Matcher matcher = pattern.matcher(scanner.nextLine());
                if (matcher.matches()) {
                    String installedVersionCode = matcher.group(1);
                    install = !REQUIRED_APK_VERSION_CODE.equals(installedVersionCode);
                }
            }
        } finally {
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                // Overwrite any pending exception, the command just failed
                throw new CommandExecutionException(command, exitCode);
            }
        }
        return install;
    }


    private static void printUsage() {
        StringBuilder builder = new StringBuilder("Syntax: gnirehtet (");
        Command[] commands = Command.values();
        for (int i = 0; i < commands.length; ++i) {
            if (i != 0) {
                builder.append('|');
            }
            builder.append(commands[i].command);
        }
        builder.append(") ...").append(NL);

        for (Command command : commands) {
            builder.append(NL);
            appendCommandUsage(builder, command);
        }

        System.err.print(builder.toString());
    }

    private static void appendCommandUsage(StringBuilder builder, Command command) {
        builder.append("  gnirehtet ").append(command.command);
        if ((command.acceptedParameters & CommandLineArguments.PARAM_SERIAL) != 0) {
            builder.append(" [serial]");
        }
        if ((command.acceptedParameters & CommandLineArguments.PARAM_DNS_SERVER) != 0) {
            builder.append(" [-d DNS[,DNS2,...]]");
        }
        if ((command.acceptedParameters & CommandLineArguments.PARAM_PORT) != 0) {
            builder.append(" [-p PORT]");
        }
        if ((command.acceptedParameters & CommandLineArguments.PARAM_ROUTES) != 0) {
            builder.append(" [-r ROUTE[,ROUTE2,...]]");
        }
        if ((command.acceptedParameters & CommandLineArguments.PARAM_STOP_ON_DISCONNECT) != 0) {
            builder.append(" [--stop-on-disconnect]");
        }
        if ((command.acceptedParameters & CommandLineArguments.PARAM_INHERIT_NETWORK) != 0) {
            builder.append(" [--inherit-network]");
        }
        if ((command.acceptedParameters & CommandLineArguments.PARAM_STOP_ON_DISCONNECT) != 0) {
            builder.append(NL);
            builder.append("      --stop-on-disconnect releases the VPN after 12 seconds offline.");
        }
        if ((command.acceptedParameters & CommandLineArguments.PARAM_INHERIT_NETWORK) != 0) {
            builder.append(NL).append("      --inherit-network follows default network metering on Android 10+.");
        }
        builder.append(NL);
        String[] descLines = command.getDescription().split("\n");
        for (String descLine : descLines) {
            builder.append("      ").append(descLine).append(NL);
        }
    }

    private static void printCommandUsage(Command command) {
        StringBuilder builder = new StringBuilder();
        appendCommandUsage(builder, command);
        System.err.print(builder.toString());
    }

    public static void main(String... args) throws Exception {
        if (args.length == 0) {
            printUsage();
            return;
        }

        String cmd = args[0];
        for (Command command : Command.values()) {
            if (cmd.equals(command.command)) {
                // forget args[0] containing the command name
                String[] commandArgs = Arrays.copyOfRange(args, 1, args.length);

                CommandLineArguments arguments;
                try {
                    arguments = CommandLineArguments.parse(command.acceptedParameters, commandArgs);
                } catch (IllegalArgumentException e) {
                    Log.e(TAG, e.getMessage());
                    printCommandUsage(command);
                    System.exit(2);
                    return;
                }

                command.execute(arguments);
                return;
            }
        }

        if ("rt".equals(cmd)) {
            Log.e(TAG, "The 'rt' command has been renamed to 'run'. Try 'gnirehtet run' instead.");
            printCommandUsage(Command.RUN);
        } else {
            Log.e(TAG, "Unknown command: " + cmd);
            printUsage();
        }
    }
}
