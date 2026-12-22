# Compila inicio-canales.apk sin Gradle: Android SDK (platform 34, build-tools 36.0.0) y un JDK 17 o superior.
$ErrorActionPreference = 'Stop'
$here = $PSScriptRoot; $sdk = "$env:LOCALAPPDATA\Android\Sdk"; $bt = "$sdk\build-tools\36.0.0"; $jar = "$sdk\platforms\android-34\android.jar"
$jdk = 'C:\Program Files\Android\Android Studio\jbr'; $env:JAVA_HOME = $jdk; $env:Path = "$jdk\bin;$env:Path"
$w = Join-Path $env:TEMP 'inicio-canales-build'
if (Test-Path $w) { Remove-Item $w -Recurse -Force }
New-Item -ItemType Directory $w, "$w\src", "$w\cls", "$w\dex" | Out-Null
function Test-Exit($what) { if ($LASTEXITCODE -ne 0) { throw "fallo: $what" } }
Copy-Item "$here\src\*" "$w\src" -Recurse; Copy-Item "$here\res" "$w\res" -Recurse; Copy-Item "$here\AndroidManifest.xml" $w
& "$bt\aapt2.exe" compile --dir "$w\res" -o "$w\res.zip"; Test-Exit 'aapt2 compile'
& "$bt\aapt2.exe" link -o "$w\base.apk" -I $jar --manifest "$w\AndroidManifest.xml" --version-code 1 --version-name 1.0 "$w\res.zip"; Test-Exit 'aapt2 link'
$java = (Get-ChildItem "$w\src" -Recurse -Filter *.java).FullName
& "$jdk\bin\javac.exe" -nowarn -Xlint:-options -encoding UTF-8 -source 11 -target 11 -classpath $jar -d "$w\cls" $java; Test-Exit 'javac'
$cls = (Get-ChildItem "$w\cls" -Recurse -Filter *.class).FullName
& "$jdk\bin\java.exe" -cp "$bt\lib\d8.jar" com.android.tools.r8.D8 --release --min-api 26 --lib $jar --output "$w\dex" $cls; Test-Exit 'd8'
Push-Location "$w\dex"; & "$jdk\bin\jar.exe" uf "$w\base.apk" classes.dex; Pop-Location; Test-Exit 'jar'
& "$bt\zipalign.exe" -f 4 "$w\base.apk" "$w\alineado.apk"; Test-Exit 'zipalign'
# Firma local: conserva firma.jks, hace falta la misma para actualizar la app sin desinstalarla.
if (-not (Test-Path "$here\firma.jks")) {
    & "$jdk\bin\keytool.exe" -genkeypair -keystore "$here\firma.jks" -storepass inicio-canales -alias inicio -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Inicio Canales'; Test-Exit 'keytool'
}
& "$jdk\bin\java.exe" -jar "$bt\lib\apksigner.jar" sign --ks "$here\firma.jks" --ks-pass pass:inicio-canales --ks-key-alias inicio --out "$here\inicio-canales.apk" "$w\alineado.apk"; Test-Exit 'apksigner'
Remove-Item $w -Recurse -Force
"{0:N0} KB  {1}" -f ((Get-Item "$here\inicio-canales.apk").Length / 1KB), 'inicio-canales.apk'
