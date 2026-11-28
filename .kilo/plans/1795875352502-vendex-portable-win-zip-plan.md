# Plan: Generate Vendex-portable-win.zip in dist

## Goal
Produce a portable Windows ZIP in the `dist/` directory that contains a self‑contained Java application (jpackage *app‑image*). The ZIP should allow a Windows user to unpack and run Vendex without installing a JDK.

## Constraints
- Execution environment is Linux (current host). The ZIP will be created on‑demand; on a Windows host the same steps would be performed with the `.bat` script, but the plan documents the required actions.
- The ZIP must include the `Vendex` folder produced by `jpackage --type app-image`, not the minimal jar‑only distribution already present in `dist/Vendex-portable-win.zip`.
- No source‑code changes are required; only build‑and‑package commands and ZIP creation.

## Steps
1. **Ensure JDK 17+ and jpackage available**  
   Verify `java -version` returns JDK 17+ and `jpackage --version` succeeds.  
2. **Compile the project**  
   Run `./mvnw clean package -DskipTests -q` to produce `target/Vendex-2.0-SNAPSHOT.jar`.
3. **Create the app‑image**  
   Execute `jpackage --input target --name Vendex --app-version 2.0.0 --vendor "Vendex Repuestos" --description "Vendex - cliente produccion. Se conecta a la BD existente del servidor (sin instalar PostgreSQL)." --main-jar Vendex-2.0-SNAPSHOT.jar --main-class com.vendex.Launcher --icon src/main/resources/img/LogoVendex.png --type app-image --java-options "-Xmx1024m" --java-options "-Xms128m" --java-options "--enable-native-access=ALL-UNNAMED" --dest dist`  
   This creates `dist/Vendex/` containing the executable and a bundled JRE.
4. **Package the app‑image into a ZIP**  
   On a Windows host: `powershell -Command "Compress-Archive -Path 'dist\Vendex' -DestinationPath 'dist\Vendex-portable-win.zip' -Force"`.  
   On the current Linux host (for documentation): `zip -r dist/Vendex-portable-win.zip dist/Vendex`.  
   The resulting ZIP will contain the `Vendex` folder with its internal `bin\Vendex.exe`, `jre`, and supporting files.
5. **Verify the ZIP**  
   List its contents (`unzip -l dist/Vendex-portable-win.zip`) and confirm the presence of `Vendex.exe`, `jre`, and `run.bat`‑equivalent scripts.
6. **Clean‑up (optional)**  
   Remove the temporary `dist/Vendex` folder if desired, keeping only the ZIP.

## Acceptance Criteria
- `dist/Vendex-portable-win.zip` exists and, when extracted on a Windows machine, yields a `Vendex` directory that launches the application via `Vendex.exe` (or the provided script) without requiring a separate JDK installation.
- The ZIP size is comparable to the existing `Vendex-portable-win.zip` (≈ 65 MB) or larger if a bundled JRE is included.

## Risks
- If `jpackage` is not available (missing JDK 17+), the plan stalls at step 2.
- On Linux, `zip` may not be installed; install via `apt-get install zip` if needed.
- The resulting ZIP may be larger than the current jar‑only zip because of the bundled JRE.

## Validation
- After step 4, run `unzip -l dist/Vendex-portable-win.zip` and verify the expected file layout.
- On a Windows test machine, extract the ZIP and execute `Vendex/Vendex.exe` (or the generated script) to confirm the application starts and prompts for server connection as documented in `LEEME-PRODUCCION.txt`.