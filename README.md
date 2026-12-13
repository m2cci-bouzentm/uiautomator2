# uiautomator2 (unofficial fork)

Personal, unofficial fork of [openatx/uiautomator2](https://github.com/openatx/uiautomator2), not affiliated with or endorsed by its authors.
The upstream README is kept as [README.upstream.md](./README.upstream.md).

## Fork changes

- **Token auth**: `--token-file <path>` (32+ characters) makes the device server listen on all interfaces and require
  `Authorization: Bearer <token>` on every request, 401 otherwise. Without it the server only listens on 127.0.0.1.
- **`POST /shell`**: `{"command": "...", "timeoutSeconds": 30}` runs a command as the `shell` user and returns
  `exitCode`, `stdout`, `stderr`. Only enabled with a token.
- **No adb after start**: started once over adb and detached, the server keeps serving with wireless debugging off.
  A reboot stops it. The token travels in plain HTTP, so call it over a VPN such as Tailscale.

## Start

```sh
adb push server/app/build/outputs/apk/debug/app-debug.apk /data/local/tmp/u2-auth.apk
adb shell 'umask 077; cat > /data/local/tmp/u2-token' < token.txt
adb shell "setsid nohup sh -c 'CLASSPATH=/data/local/tmp/u2-auth.apk exec app_process / com.github.uiautomator2.Console -p 9009 -t /data/local/tmp/u2-token' > /dev/null 2>&1 < /dev/null &"
curl -X POST -H "Authorization: Bearer $TOKEN" http://<phone>:9009/ping
```
