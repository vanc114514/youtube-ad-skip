# Windows x64. Only the local .tools directory is used for downloaded dependencies.
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

function Invoke-Checked([string]$Executable, [string[]]$Arguments) {
    & $Executable @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Executable returned $LASTEXITCODE" }
}

function Get-BuildFile([string]$Name, [string]$Url, [string]$Sha256) {
    $file = ".tools/$Name"
    if (!(Test-Path -LiteralPath $file)) {
        Invoke-Checked curl.exe @('-fLsS','--retry','2','-o',"$file.part",$Url)
        if ((Get-FileHash -LiteralPath "$file.part" -Algorithm SHA256).Hash -ne $Sha256) {
            throw "SHA256 mismatch for $file.part"
        }
        Move-Item -LiteralPath "$file.part" -Destination $file
    }
    if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $Sha256) {
        throw "SHA256 mismatch for $file"
    }
    if ($Name.EndsWith('.zip')) {
        Invoke-Checked tar.exe @('-xf',$file,'-C','.tools')
    }
}

New-Item -ItemType Directory -Force -Path '.tools','dist','.signing' | Out-Null
$javaBin = (Get-ChildItem -Path '.tools/jdk-*/bin/java.exe' | Select-Object -First 1).DirectoryName
if (!$javaBin -and $env:JAVA_HOME) { $javaBin = Join-Path $env:JAVA_HOME 'bin' }
if (!$javaBin) { $javaBin = (Get-Command javac.exe -ErrorAction SilentlyContinue).DirectoryName }
if (!$javaBin -or !(Test-Path "$javaBin/javac.exe")) {
    $jdkUrl = 'https://download.visualstudio.microsoft.com/download/pr/0c51dbc9-60e3-4f86-8bb5-c028c9b7fc63/b628e110a3ef603aa695752b657879ae/microsoft-jdk-17.0.21.1-windows-x64.zip'
    Get-BuildFile 'jdk.zip' $jdkUrl '364901796B376C427B4A0FF1CAEBC7ED37C0B055D6A1846B2E2258FC3B166683'
    $javaBin = (Get-Item -LiteralPath '.tools/jdk-17.0.21.1+2/bin').FullName
}

$google = 'https://dl.google.com/android/repository'
$sdk = '.tools/android-35/android.jar'
$bt = '.tools/android-15'
if (!(Test-Path $sdk)) {
    Get-BuildFile 'platform-35_r02.zip' "$google/platform-35_r02.zip" '0988CACAD01B38A18A47BAC14A0695F246BC76C1B06C0EEB8EB0DC825AB0C8E0'
}
if (!(Test-Path "$bt/lib/d8.jar")) {
    Get-BuildFile 'build-tools_r35_windows.zip' "$google/build-tools_r35_windows.zip" '5753C679A1B90BCF6FBC9945A2CE39DFB9E74F1DF0831A1E1866AE5B594326F0'
}
Get-BuildFile 'xposed.jar' 'https://api.xposed.info/de/robv/android/xposed/api/82/api-82.jar' 'F48C635F1C7469FDEC0E00AD2EA0B7A6B2F5B55065784A35B7CA3A84615E8E25'

$src = 'app/src/main'
$work = 'build/' + [Guid]::NewGuid().ToString('N')
New-Item -ItemType Directory -Path "$work/classes","$work/test","$work/dex" -Force | Out-Null
$java = "$javaBin/java.exe"
$javac = "$javaBin/javac.exe"
$jar = "$javaBin/jar.exe"
Invoke-Checked $javac @('-encoding','UTF-8','--release','8','-d',"$work/test",
    "$src/java/dev/local/ytskiptap/SkipDetector.java",'tests/DetectorTest.java')
Invoke-Checked $java @('-cp',"$work/test",'dev.local.ytskiptap.DetectorTest')

$files = (Get-ChildItem "$src/java" -Filter '*.java' -Recurse).FullName
Invoke-Checked $javac (@('-encoding','UTF-8','-source','8','-target','8','-bootclasspath',$sdk,
    '-classpath','.tools/xposed.jar','-d',"$work/classes") + $files)
Invoke-Checked $jar @('cf',"$work/app.jar",'-C',"$work/classes",'.')
Invoke-Checked $java @('-cp',"$bt/lib/d8.jar",'com.android.tools.r8.D8','--release','--min-api','26',
    '--lib',$sdk,'--classpath','.tools/xposed.jar','--output',"$work/dex","$work/app.jar")

Invoke-Checked "$bt/aapt2.exe" @('compile','--dir',"$src/res",'-o',"$work/res.zip")
Invoke-Checked "$bt/aapt2.exe" @('link','-I',$sdk,'--manifest',"$src/AndroidManifest.xml",
    '-A',"$src/assets",'-o',"$work/app.apk","$work/res.zip")
Invoke-Checked $jar @('uf',"$work/app.apk",'-C',"$work/dex",'classes.dex')
Invoke-Checked "$bt/zipalign.exe" @('-p','4',"$work/app.apk","$work/aligned.apk")

$key = '.signing/module.p12'
$pass = '.signing/password.txt'
if (!(Test-Path $key)) {
    if (Test-Path $pass) { throw 'Missing signing key. Restore the .signing folder before updating.' }
    $random = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($random)
    $rng.Dispose()
    [IO.File]::WriteAllText((Join-Path $PSScriptRoot $pass),[Convert]::ToBase64String($random))
    Invoke-Checked "$javaBin/keytool.exe" @('-genkeypair','-storetype','PKCS12','-keystore',$key,
        '-storepass:file',$pass,'-alias','module','-keyalg','RSA','-keysize','3072',
        '-validity','10000','-dname','CN=YT Skip Tap Local')
}
$sign = @('-jar',"$bt/lib/apksigner.jar")
Invoke-Checked $java ($sign + @('sign','--ks',$key,'--ks-pass',"file:$pass",
    '--v4-signing-enabled','false','--out',"$work/signed.apk","$work/aligned.apk"))
Invoke-Checked $java ($sign + @('verify','--verbose','--print-certs',"$work/signed.apk"))
Invoke-Checked "$bt/zipalign.exe" @('-c','4',"$work/signed.apk")
$apk = 'dist/YTSkipTap-1.0.0.apk'
Copy-Item -LiteralPath "$work/signed.apk" -Destination $apk -Force
Write-Output "Built $apk"
Write-Output (Get-FileHash $apk).Hash
