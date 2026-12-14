# Atlas Desktop 2.0

Native Java Android HOME launcher (min API 29, target 35). Build: `bash atlas-desktop/build.sh` from repository root with Android SDK command-line tools and JDK 17. Output: `atlas-desktop/build/Atlas-Desktop.apk`.

Three workspaces with separate pins and notes; draggable, resizable utility windows, minimize/maximize/restore/close; calculator, media volume, window brightness, browser URL launcher, themes, search and recent launch shortcuts. Ctrl+1/2/3 switches workspaces; Ctrl+F searches; Ctrl+N opens notes; Ctrl+K opens calculator. Select Atlas as default home app.

Utility windows exist only inside Atlas; third-party apps launch normally. Window geometry and open-window state are not persisted across process death or theme changes. No privileged window management or external display desktop mode. No background service. Development signing; preserve local key for upgrades.

AI engineering: 17 Cloudflare calls, 12 substantive replies from Qwen 2.5 Coder 32B and Llama 3.3 70B; five GLM 4.7 Flash calls returned empty visible content. Recommendations were reviewed rather than blindly applied.

Manual acceptance checks: select default home, rotate and unlock orientation, switch all three desktops, pin independently, reopen notes after restart, move/resize/maximize/minimize windows, test calculator division by zero, change themes, test keyboard and media controls, open external app and return home.
