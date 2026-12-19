param([Parameter(Mandatory)][string]$Jar,[Parameter(Mandatory)][string]$Database,[string]$Device='emulator-5554')
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Set-Location $root
if($Database -ne 'edudrive_final_m2_1218_test'){throw 'Utiliser uniquement la base dédiée à la recette finale.'}
$jarPath=(Resolve-Path $Jar).Path
foreach($line in Get-Content -LiteralPath .env){if($line -match '^\s*(POSTGRES_(?:USER|PASSWORD|PORT))=(.+)$'){[Environment]::SetEnvironmentVariable($Matches[1],$Matches[2].Trim().Trim('"').Trim("'"),'Process')}}
$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','Machine')
$env:PATH=(Join-Path $env:JAVA_HOME 'bin')+';'+$env:PATH
$dbPort=if($env:POSTGRES_PORT){$env:POSTGRES_PORT}else{'5432'}
$env:DB_URL="jdbc:postgresql://127.0.0.1:$dbPort/$Database"
$env:SPRING_DATASOURCE_URL=$env:DB_URL
$probe=[Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,0)
$probe.Start()
$port=$probe.LocalEndpoint.Port
$probe.Stop()
$logs=Join-Path $root 'mobile\build\validation'
New-Item -Force -ItemType Directory $logs | Out-Null
$server=Start-Process -FilePath (Join-Path $env:JAVA_HOME 'bin\java.exe') -ArgumentList @('-jar',('"'+$jarPath+'"'),"--server.port=$port",'--server.address=127.0.0.1') -PassThru -WindowStyle Hidden -RedirectStandardOutput "$logs\pair-server.log" -RedirectStandardError "$logs\pair-server-err.log"
$adb=Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
try {
  $ready=$false
  for($n=0;$n -lt 100;$n++){
    if($server.HasExited){throw "Spring arrêté, consulter pair-server.log."}
    try{if((Invoke-WebRequest "http://127.0.0.1:$port/v3/api-docs" -TimeoutSec 2).StatusCode -eq 200){$ready=$true;break}}catch{}
    Start-Sleep -Milliseconds 900
  }
  if(!$ready){throw 'Spring indisponible.'}
  Get-Content -Raw -Encoding UTF8 database/fixtures/m1_demo_data.sql | docker compose exec -T -e 'PGOPTIONS=-c edudrive.allow_demo=on' postgres psql -U $env:POSTGRES_USER -d $Database -v ON_ERROR_STOP=1 --single-transaction *> "$logs\android-seed.log"
  if($LASTEXITCODE){throw 'Chargement de la fixture M1 en échec.'}
  docker compose exec -T postgres psql -U $env:POSTGRES_USER -d $Database -v ON_ERROR_STOP=1 -c "insert into lesson_types(id,name,license_category,duration_minutes) values ('923f7e80-0000-4000-a000-123450001234','Recette Android','B',60) on conflict(id) do nothing"
  if($LASTEXITCODE){throw 'Type de recette absent.'}
  & $adb -s $Device reverse "tcp:$port" "tcp:$port"
  if($LASTEXITCODE){throw 'Émulateur indisponible.'}
  Set-Location mobile
  $url="http://127.0.0.1:$port"
  flutter test --no-pub integration_test/planning_app_test.dart -d $Device "--dart-define=EDUDRIVE_BACKEND_TEST_URL=$url" "--dart-define=EDUDRIVE_API_URL=$url" --dart-define=EDUDRIVE_TEST_ACCOUNT=salma.eleve@edudrive.demo --dart-define=EDUDRIVE_TEST_PASSWORD=Demo2026! --reporter expanded *> "$logs\android-integrated.log"
  $code=$LASTEXITCODE
  Get-Content "$logs\android-integrated.log" -Tail 12
  if($code){throw 'Échec de la recette Android.'}
}finally{
  & $adb -s $Device reverse --remove "tcp:$port"
  if(!$server.HasExited){Stop-Process -Id $server.Id}
}
