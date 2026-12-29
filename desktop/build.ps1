# Build on Windows with JDK 21. Creates a portable application with bundled Java.
param([switch]$SkipTests)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$build = Join-Path $PSScriptRoot 'build'
$classes = Join-Path $build 'classes'
$testClasses = Join-Path $build 'test-classes'
$input = Join-Path $build 'input'
$dist = Join-Path $build 'dist'
foreach ($p in @($classes,$testClasses,$input,$dist)) {
    if (Test-Path -LiteralPath $p) { Remove-Item -LiteralPath $p -Recurse -Force }
    New-Item -ItemType Directory -Path $p | Out-Null
}
$sources = @(Get-ChildItem -LiteralPath 'src' -Recurse -Filter '*.java' | ForEach-Object { $_.FullName })
if ($sources.Count -eq 0) { throw 'Java sources not found.' }
& javac -encoding UTF-8 --release 17 -d $classes @sources
if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }
if (-not $SkipTests) {
    $tests = @(Get-ChildItem -LiteralPath 'test' -Recurse -Filter '*.java' | ForEach-Object { $_.FullName })
    & javac -encoding UTF-8 --release 17 -cp $classes -d $testClasses @tests
    if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed.' }
    & java '-Djava.awt.headless=true' -cp "$classes;$testClasses" com.jedesign.vector.ProTest (Join-Path $build 'test-results')
    if ($LASTEXITCODE -ne 0) { throw 'Tests failed.' }
    & java '-Djava.awt.headless=true' -cp "$classes;$testClasses" com.jedesign.vector.CanvasTest
    if ($LASTEXITCODE -ne 0) { throw 'Canvas regression tests failed.' }
    & java '-Djava.awt.headless=true' -cp "$classes;$testClasses" com.jedesign.vector.QualityTest (Join-Path $build 'quality-results')
    if ($LASTEXITCODE -ne 0) { throw 'Quality and shape editing tests failed.' }
    & java '-Djava.awt.headless=true' -cp "$classes;$testClasses" com.jedesign.vector.PrecisionTest (Join-Path $build 'precision-results')
    if ($LASTEXITCODE -ne 0) { throw 'Precision curve tests failed.' }
    & java '-Djava.awt.headless=true' -cp "$classes;$testClasses" com.jedesign.vector.ColorTraceTest (Join-Path $build 'color-results')
    if ($LASTEXITCODE -ne 0) { throw 'Single color trace tests failed.' }
    & java '-Djava.awt.headless=true' -cp "$classes;$testClasses" com.jedesign.vector.EnhancerTest (Join-Path $build 'enhancer-results')
    if ($LASTEXITCODE -ne 0) { throw 'Enhancer tests failed.' }
    & java '-Djava.awt.headless=true' -cp "$classes;$testClasses" com.jedesign.vector.IllustrationTest (Join-Path $build 'illustration-results')
    if ($LASTEXITCODE -ne 0) { throw 'Illustration tests failed.' }
    & java '-Djava.awt.headless=true' -cp "$classes;$testClasses" com.jedesign.vector.UltraTraceTest (Join-Path $build 'ultra-results')
    if ($LASTEXITCODE -ne 0) { throw 'Ultra precision tests failed.' }
    & java '-Djava.awt.headless=true' -cp "$classes;$testClasses" com.jedesign.vector.RestoreTraceTest (Join-Path $build 'restore-results')
    if ($LASTEXITCODE -ne 0) { throw 'Smart restoration tests failed.' }
    & java '-Djava.awt.headless=true' -cp "$classes;$testClasses" com.jedesign.vector.StudioTraceTest (Join-Path $build 'studio-results')
    if ($LASTEXITCODE -ne 0) { throw 'Studio precision tests failed.' }
    & java '-Djava.awt.headless=true' -cp "$classes;$testClasses" com.jedesign.vector.SmoothTraceTest (Join-Path $build 'smooth-results')
    if ($LASTEXITCODE -ne 0) { throw 'Smooth curve tests failed.' }
    & java '-Djava.awt.headless=true' -cp "$classes;$testClasses" com.jedesign.vector.FlowTraceTest (Join-Path $build 'flow-results')
    if ($LASTEXITCODE -ne 0) { throw 'Contour flow tests failed.' }
    & java '-Djava.awt.headless=true' -cp "$classes;$testClasses" com.jedesign.vector.HighResTraceTest (Join-Path $build 'logo-hd-results')
    if ($LASTEXITCODE -ne 0) { throw 'Logo HD tests failed.' }
    & java '-Djava.awt.headless=true' -cp "$classes;$testClasses" com.jedesign.vector.ImportOrderTest (Join-Path $build 'import-order-results')
    if ($LASTEXITCODE -ne 0) { throw 'HD import order tests failed.' }
}
$jar = Join-Path $input 'JE-Design-Vector-Pro.jar'
& jar --create --file $jar --main-class com.jedesign.vector.ProApp -C $classes .
if ($LASTEXITCODE -ne 0) { throw 'JAR creation failed.' }
& jpackage --type app-image --dest $dist --input $input --name JE-Design-Vector-Pro --main-jar JE-Design-Vector-Pro.jar --main-class com.jedesign.vector.ProApp --app-version 2.7.1 --vendor 'JE DESIGN' --java-options '-Xmx1536m' --add-modules java.desktop
if ($LASTEXITCODE -ne 0) { throw 'Windows app-image build failed.' }
$app = Join-Path $dist 'JE-Design-Vector-Pro'
$exe = Join-Path $app 'JE-Design-Vector-Pro.exe'
if (-not (Test-Path -LiteralPath $exe)) { throw 'Windows launcher not found.' }
Copy-Item -LiteralPath 'README-WINDOWS.txt' -Destination $app
$zip = Join-Path $build 'JE-DESIGN-VECTOR-PRO-WINDOWS.zip'
if (Test-Path -LiteralPath $zip) { Remove-Item -LiteralPath $zip -Force }
Compress-Archive -LiteralPath $app -DestinationPath $zip -CompressionLevel Optimal
Write-Host "BUILD WINDOWS SUCCESS: $zip"
