@echo off
setlocal EnableExtensions
chcp 65001 >nul
title Ludexandria - Arranque
cd /d "%~dp0"

echo ==================================================
echo   Ludexandria - arranque de backend y frontend
echo ==================================================
echo.

rem ---------- 1. Herramientas necesarias ----------
where java >nul 2>&1
if errorlevel 1 goto :sin_java
where mvn >nul 2>&1
if not errorlevel 1 goto :mvn_ok
call :buscar_maven
where mvn >nul 2>&1
if errorlevel 1 goto :sin_mvn
:mvn_ok
where npm >nul 2>&1
if errorlevel 1 goto :sin_npm

for /f "tokens=3" %%v in ('java -version 2^>^&1 ^| findstr /i /c:"version"') do set "JVER=%%~v"
for /f "delims=." %%m in ("%JVER%") do set "JMAJOR=%%m"
if defined JMAJOR if %JMAJOR% LSS 25 goto :java_antiguo
echo [OK] Java %JVER%, Maven y npm encontrados.

rem ---------- 2. Configuracion del backend (backend\.env, no se sube a Git) ----------
if exist "backend\.env" goto :cargar_env
if not exist "backend\.env.example" goto :sin_ejemplo
copy "backend\.env.example" "backend\.env" >nul
echo.
echo Se ha creado backend\.env a partir de .env.example.
echo Se va a abrir el Bloc de notas. Escribe DATABASE_PASSWORD (la contrasena de tu MySQL)
echo GEMINI_API_KEY y, opcionalmente, VERCEL_API_KEY como respaldo. Guarda el archivo y cierra el Bloc de notas.
echo (JWT_SECRET se genera solo si lo dejas vacio.)
notepad "backend\.env"

:cargar_env
for /f "usebackq eol=# tokens=1,* delims==" %%A in ("backend\.env") do set "%%A=%%B"

if defined JWT_SECRET goto :jwt_ok
echo Generando JWT_SECRET (se guarda en backend\.env)...
for /f "delims=" %%S in ('powershell -NoProfile -Command "$b=New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)"') do set "JWT_SECRET=%%S"
if not defined JWT_SECRET goto :sin_jwt
findstr /v /b /c:"JWT_SECRET=" "backend\.env" > "backend\.env.tmp"
>>"backend\.env.tmp" echo JWT_SECRET=%JWT_SECRET%
move /y "backend\.env.tmp" "backend\.env" >nul
:jwt_ok
if not defined SERVER_PORT set "SERVER_PORT=8081"

rem ---------- 3. MySQL ----------
powershell -NoProfile -Command "try{$c=New-Object Net.Sockets.TcpClient;$c.Connect('127.0.0.1',3306);$c.Close();exit 0}catch{exit 1}" >nul 2>&1
if not errorlevel 1 goto :mysql_ok
where docker >nul 2>&1
if errorlevel 1 goto :mysql_no
docker start ludexandria-mysql >nul 2>&1
if errorlevel 1 goto :mysql_no
echo Iniciando MySQL en Docker (ludexandria-mysql). Esperando 15 segundos...
timeout /t 15 /nobreak >nul
goto :mysql_ok

:mysql_no
echo.
echo [AVISO] No responde ningun MySQL en localhost:3306.
echo Inicia MySQL (servicio de Windows o Docker) antes de usar la web.
choice /m "Quieres continuar de todos modos"
if errorlevel 2 goto :fin
:mysql_ok

rem ---------- 4. Preparar el frontend ----------
if not exist "frontend\.env.local" copy "frontend\.env.example" "frontend\.env.local" >nul
if exist "frontend\node_modules" goto :iniciar
echo Instalando dependencias del frontend (solo la primera vez)...
pushd frontend
call npm ci
set "NPM_ERR=%errorlevel%"
popd
if not "%NPM_ERR%"=="0" goto :error_npm

rem ---------- 5. Arrancar backend y frontend en dos ventanas ----------
:iniciar
echo.
echo Arrancando backend (puerto %SERVER_PORT%)...
start "Ludexandria - Backend" /D "%~dp0backend" cmd /k mvn spring-boot:run

echo Esperando a que el backend este listo (puede tardar uno o dos minutos la primera vez)...
powershell -NoProfile -Command "for($i=0;$i -lt 180;$i++){try{$c=New-Object Net.Sockets.TcpClient;$c.Connect('127.0.0.1',%SERVER_PORT%);$c.Close();exit 0}catch{Start-Sleep 1}}; exit 1"
if errorlevel 1 goto :backend_no
echo [OK] Backend en marcha.
echo Arrancando frontend (puerto 5173)...
start "Ludexandria - Frontend" /D "%~dp0frontend" cmd /k npm run dev
echo Abriendo la web...
start "" "http://localhost:5173"
echo.
echo Todo listo. Para parar la aplicacion, cierra las dos ventanas (Backend y Frontend).
goto :fin

:backend_no
echo.
echo [AVISO] El backend no ha respondido en 3 minutos. Revisa la ventana "Ludexandria - Backend":
echo normalmente es la contrasena de MySQL, MySQL apagado o un puerto ocupado.
goto :fin

rem ---------- Mensajes de error ----------
:sin_java
echo [ERROR] No se encuentra Java. Instala un JDK 25 o superior y reinicia esta ventana.
goto :error
:java_antiguo
echo [ERROR] Tienes Java %JVER%. El proyecto necesita Java 25 o superior.
goto :error
:sin_mvn
echo [ERROR] No se encuentra Maven (mvn).
echo Opciones: vuelve a ejecutar este archivo y acepta la descarga automatica,
echo o descarga Maven de https://maven.apache.org/download.cgi, descomprimelo
echo y anade su carpeta bin al PATH (reinicia esta ventana despues).
goto :error
:sin_npm
echo [ERROR] No se encuentra Node.js/npm. Instala Node.js (version LTS) y reinicia esta ventana.
goto :error
:sin_ejemplo
echo [ERROR] No se encuentra backend\.env.example. Ejecuta este archivo desde la carpeta raiz del proyecto.
goto :error
:sin_jwt
echo [ERROR] No se pudo generar JWT_SECRET. Escribe uno (32 caracteres o mas) en backend\.env.
goto :error
:error_npm
echo [ERROR] Fallo "npm ci". Revisa los mensajes de arriba.
goto :error

:error
echo.
pause
endlocal
exit /b 1

:fin
echo.
pause
endlocal
exit /b 0

rem ---------- Subrutina: localizar o descargar Maven ----------
:buscar_maven
if defined MAVEN_HOME (
  if exist "%MAVEN_HOME%\bin\mvn.cmd" (
    set "PATH=%MAVEN_HOME%\bin;%PATH%"
    goto :eof
  )
)
if defined M2_HOME (
  if exist "%M2_HOME%\bin\mvn.cmd" (
    set "PATH=%M2_HOME%\bin;%PATH%"
    goto :eof
  )
)
set "MVN_LOCAL=%LOCALAPPDATA%\Ludexandria\apache-maven-3.9.9"
if exist "%MVN_LOCAL%\bin\mvn.cmd" (
  set "PATH=%MVN_LOCAL%\bin;%PATH%"
  goto :eof
)
rem Maven que viene incluido en IntelliJ IDEA
for /d %%D in ("%ProgramFiles%\JetBrains\IntelliJ IDEA*") do (
  if exist "%%D\plugins\maven\lib\maven3\bin\mvn.cmd" (
    set "PATH=%%D\plugins\maven\lib\maven3\bin;%PATH%"
    goto :eof
  )
)
for /d %%D in ("%LOCALAPPDATA%\Programs\IntelliJ IDEA*") do (
  if exist "%%D\plugins\maven\lib\maven3\bin\mvn.cmd" (
    set "PATH=%%D\plugins\maven\lib\maven3\bin;%PATH%"
    goto :eof
  )
)
echo.
echo No se encuentra Maven en este equipo.
echo Puedo descargarlo ahora (unos 10 MB) en %LOCALAPPDATA%\Ludexandria
choice /m "Descargar Maven 3.9.9"
if errorlevel 2 goto :eof
powershell -NoProfile -Command "[Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; $z=Join-Path $env:TEMP 'ludexandria-maven.zip'; Invoke-WebRequest 'https://archive.apache.org/dist/maven/maven-3/3.9.9/binaries/apache-maven-3.9.9-bin.zip' -OutFile $z -UseBasicParsing; Expand-Archive -Path $z -DestinationPath (Join-Path $env:LOCALAPPDATA 'Ludexandria') -Force; Remove-Item $z"
if exist "%MVN_LOCAL%\bin\mvn.cmd" set "PATH=%MVN_LOCAL%\bin;%PATH%"
goto :eof
