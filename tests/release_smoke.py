"""Offline release tests. Run with Python 3 on a Unix test machine with port
5037 free, passing one or more extracted bundle directories. No phone required.
"""
import os
from pathlib import Path
import shutil
import signal
import socket
import subprocess
import sys
import tempfile
import time


def wait_until(predicate):
    for _ in range(100):
        if predicate():
            return
        time.sleep(0.05)
    raise AssertionError("Timed out waiting for launcher")


def devices(conn, text):
    data = text.encode()
    conn.sendall(("%04x" % len(data)).encode() + data)


def accept(server):
    conn, _ = server.accept()
    conn.settimeout(5)
    assert conn.recv(22, socket.MSG_WAITALL) == b"0012host:track-devices"
    conn.sendall(b"OKAY")
    return conn


def check(root, server, work):
    bundle = work / "USB tools"
    shutil.copytree(root, bundle)
    launcher = bundle / "gnirehtet"
    link = work / "via link"
    link.symlink_to(launcher.relative_to(work))
    log = work / "events"
    log.touch()
    adb = work / "mock adb"
    adb.write_text("""#!/bin/sh
echo "$*" >> "$EVENTS"
case "$*" in
    get-serialno) echo target ;;
    *"dumpsys package com.github.wenhsi907.gnirehtet")
        echo "    versionCode=$CLIENT_CODE minSdk=21 targetSdk=29" ;;
esac
""")
    adb.chmod(0o755)
    env = dict(os.environ, ADB=str(adb), EVENTS=str(log), CLIENT_CODE="12")
    env.pop("GNIREHTET_APK", None)

    def run(*args, success=True):
        result = subprocess.run([str(link), *args], cwd=work, env=env,
                                stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                timeout=8, text=True)
        assert (result.returncode == 0) == success, (args, result.stdout)
        return result.stdout

    run("install")
    assert log.read_text().strip() == "install -r " + str(bundle / "gnirehtet.apk")
    env["GNIREHTET_APK"] = str(work / "my app.apk")
    Path(env["GNIREHTET_APK"]).touch()
    run("install")
    assert log.read_text().splitlines()[-1] == "install -r " + env["GNIREHTET_APK"]
    env["GNIREHTET_APK"] = str(work / "absent.apk")
    log.write_text("")
    assert "GNIREHTET_APK" in run("reinstall", success=False)
    assert not log.read_text()
    run("start")
    assert "install -r" not in log.read_text()
    env["CLIENT_CODE"] = "11"
    log.write_text("")
    assert "GNIREHTET_APK" in run("start", success=False)
    assert "reverse" not in log.read_text() and "install -r" not in log.read_text()
    env.pop("GNIREHTET_APK")
    run("start")
    assert "install -r " + str(bundle / "gnirehtet.apk") in log.read_text()
    assert "stopOnDisconnect" not in log.read_text()
    assert "inheritNetwork" not in log.read_text()
    env["CLIENT_CODE"] = "12"
    run("stop", "--stop-on-disconnect", success=False)
    run("stop", "--inherit-network", success=False)
    run("start", "--inherit-network", "--inherit-network", success=False)
    log.write_text("")
    run("start", "--inherit-network")
    assert log.read_text().count("--ez inheritNetwork true") == 1
    assert "stopOnDisconnect" not in log.read_text()
    log.write_text("")
    with socket.socket() as listener:
        listener.bind(("127.0.0.1", 0))
        listener.listen()
        port = str(listener.getsockname()[1])
        for cmd in ("run", "autorun", "relay"):
            assert "-p" in run(cmd, "-p", port, success=False)
        assert not log.read_text()
    options = ["run", "-p", port, "-d", "1.1.1.1", "-r", "10.0.0.0/8",
               "--stop-on-disconnect", "--inherit-network"]
    proc = subprocess.Popen([str(link), *options], cwd=work, env=env)
    try:
        with accept(server) as conn:
            devices(conn, "target\tdevice\nother\tdevice\n")
            before = log.read_text()
            assert before.count(".START ") == 1, before
            run("run", "-p", port, success=False)
            assert proc.poll() is None and log.read_text() == before
            devices(conn, "other\tdevice\n")
            devices(conn, "other\tdevice\ntarget\toffline\n")
            devices(conn, "other\tdevice\ntarget\tdevice\n")
            devices(conn, "target\tdevice\n")
            wait_until(lambda: log.read_text().count(".START ") == 2)
        # ADB restarted while the phone stayed plugged in.
        with accept(server) as conn:
            devices(conn, "other\tdevice\ntarget\tdevice\n")
            wait_until(lambda: log.read_text().count(".START ") == 3)
            proc.send_signal(signal.SIGINT)
            proc.wait(timeout=6)
            calls = log.read_text()
            assert "-s other" not in calls, calls
            assert calls.count("-s target reverse localabstract:gnirehtet tcp:" + port) == 3, calls
            starts = [line for line in calls.splitlines() if ".START " in line]
            assert len(starts) == 3, starts
            for line in starts:
                assert "--esa dnsServers 1.1.1.1 --esa routes 10.0.0.0/8" in line
                assert line.count("--ez inheritNetwork true") == 1, line
                assert line.count("--ez stopOnDisconnect true") == 1, line
            assert calls.count("-s target shell am start -a com.genymobile.gnirehtet.STOP ") == 1, calls
    finally:
        if proc.poll() is None:
            proc.kill()
            proc.wait()
    print(root.name, "PASS", flush=True)


if __name__ == "__main__":
    with socket.socket() as server:
        server.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        server.bind(("127.0.0.1", 5037))
        server.listen()
        server.settimeout(8)
        for path in sys.argv[1:]:
            with tempfile.TemporaryDirectory() as tmp:
                check(Path(path).resolve(), server, Path(tmp).resolve())
