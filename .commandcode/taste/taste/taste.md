# Taste
- Commit after each individual task/plan item rather than batching a whole phase into one commit. Confidence: 0.7
- Stop at the end of a phase/plan item and wait for explicit go-ahead before starting the next one. Confidence: 0.75
- Before declaring a tool/SDK unavailable, search local user-level installs (`~/.local`, `~/.sdkman`, `~/.gradle/jdks`, snap, flatpak, IDE-bundled JBR); don't conclude "not installed" from PATH alone. Confidence: 0.7
- For this Android project, run Gradle compile/ktlint checks with `JAVA_HOME=~/.local/share/jdks/jdk-17.0.21.1+2`. Confidence: 0.6
- Prefers compact, minimal UI chrome: smaller text (as long as it stays readable), thin progress indicators, dropping redundant readouts (e.g. percentage) from status bars, and dense lists — tightly grouped rows with no per-item card/background (e.g. "keep the listing close, don't put background on each track" for album track lists). Confidence: 0.7
- Do not add a co-author trailer (e.g. `Co-authored-by: Claude`) to commit messages. Confidence: 0.85
