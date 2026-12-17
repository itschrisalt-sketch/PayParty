# PayParty (Fabric 1.21.11, client side)

## Build on GitHub
1. Make a new repo and upload everything inside this folder, including `.github`.
2. Open the Actions tab, wait for "build", download `PayParty-jar`.
3. Put `payparty-1.0.0.jar` (from that zip) and Fabric API in your mods folder.

If the web upload skips `.github`: Add file > Create new file, name it
`.github/workflows/build.yml`, and paste the contents of that file.

## Commands
- `/payparty test 5K` (also 2M, 200M, 1B): preview a payment
- `/payparty show drop|rocket|crash|arcade|wheel|vault`
- `/payparty top` or J: leaderboard (per server)
- K: skip the current show
- `/payparty clear`, `/payparty reset`, `/payparty reload`

## Settings
`config/payparty.json`: amounts for each tier, sounds, volume, and the chat patterns.
