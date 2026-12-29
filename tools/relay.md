# tools/relay.py

Forwards a port on this computer to the TV's ADB port. Use it when your coding assistant runs its commands in
a sandbox that can reach this computer but not other devices on your network. Claude Code on macOS is the
usual case: Local Network privacy blocks its sandbox, so `tools/tv.py` times out or says "No route to host"
even though the TV answers from an ordinary terminal.

```bash
# In an ordinary terminal (Terminal, iTerm, VS Code), and leave it running:
tools/venv/bin/python -I tools/relay.py 192.168.1.50

# Then, wherever the assistant runs the tools:
export TV_HOST=127.0.0.1 TV_PORT=15555
tools/venv/bin/python -I tools/tv.py --probe
```

- **Options:** `--tv-port` if the TV's ADB port isn't 5555, or give it with the address (`192.168.1.50:5877`);
  `--port` for another local port (run one relay per TV, each on its own port), or `--port 0` to have a free
  one picked - the port it got is in the line it prints. The TV's address defaults to
  `$TV_HOST` and its port to `$TV_PORT`, as for `tools/tv.py`.
- **It prints the `TV_HOST`/`TV_PORT` to use**, and one line each time it can't reach the TV.
- **Stop it with Ctrl-C** when you're done.
- **Check that ADB is closed from an ordinary terminal**, at the TV's IP: `tools/adb-closed.py 192.168.1.50`.
  Through the relay, `127.0.0.1` answers for the relay, not for the TV, and from the sandbox the TV's IP does
  not answer at all, which proves nothing. With the tools' `TV_HOST`/`TV_PORT` still exported in that
  terminal, it stops at "TV_PORT=15555 is a relay's port": run `unset TV_HOST TV_PORT` first.

## Safety

- **It listens on `127.0.0.1` only**, never on your network, and has no option to change that. Other
  devices can't use it to reach your TV.
- **Programs on this computer can reach the TV's ADB port through it while it runs.** ADB still needs a key
  the TV has accepted ("Allow USB debugging?"), but stop the relay when you're done, as you'd close network
  ADB itself.

## When it fails

- **"cannot reach 192.168.1.50:5555"**, printed by the relay: the TV is off or in standby (some TVs drop off
  the network), on another network, or network debugging was switched off. The tools then see the connection
  reset by peer. If the port it names isn't the TV's, it came from a `TV_PORT` exported in this terminal: run
  `unset TV_PORT`, or give the TV's port with the address (`192.168.1.50:5555`).
- **"cannot listen on 127.0.0.1:15555"**: a relay is already running on that port. Use it, or pick another
  `--port`.
- **"TV_PORT=15555 is a relay's port"**: the tools' `TV_HOST`/`TV_PORT` are exported in this terminal, so
  the relay would forward to the TV's IP on a relay's port. Run `unset TV_HOST TV_PORT`, then give the TV's IP
  address, or give the TV's port with the address (`192.168.1.50:5555`).
- **"that is the relay itself"**: the TV's address was given as `127.0.0.1` with the relay's own port, perhaps
  from a `TV_HOST=127.0.0.1:15555` exported for the tools in this terminal. Give the TV's IP address.
- **"that is a URL, not the TV's address"** / **"that is a path, not the TV's address"**: the address came
  off a browser or a page and carries a scheme or a path (`http://192.168.1.50:5555`, `192.168.1.50/6/system`).
  Neither is part of an address, so the relay answers before it starts rather than forwarding to a host named
  for the URL. Give the IP (or IP:port) alone.
- **"that is not the TV's address: an IPv6 address goes in brackets, closed, with only a port after them"**:
  the bracketed IPv6 address is missing its `]` or has words after it (`[fe80::1`, `[fe80::1]x:5877`); only a
  `:port` may follow the closing bracket. Write it as `[fe80::1]:5555`, or give the address alone and pass
  `--tv-port`.
- **"give the TV's IP address"**: no address on the command line and no `TV_HOST` exported either (a variable
  of only spaces counts as unset). Pass the TV's IP, or export `TV_HOST` as the first example does.
- **"there is no address before the port"**: the address was given as `:5555` (or `[]:5555`), with nothing in
  front of the colon. Put the TV's IP before the port: `192.168.1.50:5555`.
- **"--port: not a port number"** / **"--tv-port: not a port number"**: the value is outside 1-65535. `--port 0`
  asks for a free local port instead; `--tv-port` has no such value, since the TV's port is the one its
  debugging listens on.
- **"not a port number: 'abc'"**, with no option in front of it: the `TV_PORT` exported in this terminal is not
  a number in 1-65535. `unset TV_PORT`, or give the TV's port with the address (`192.168.1.50:5555`).
