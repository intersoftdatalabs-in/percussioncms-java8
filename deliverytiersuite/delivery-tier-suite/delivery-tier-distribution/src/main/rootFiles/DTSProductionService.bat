@echo off
rem Licensed to the Apache Software Foundation (ASF) under one or more
rem contributor license agreements.  See the NOTICE file distributed with
rem this work for additional information regarding copyright ownership.
rem The ASF licenses this file to You under the Apache License, Version 2.0
rem (the "License"); you may not use this file except in compliance with
rem the License.  You may obtain a copy of the License at
rem
rem     http://www.apache.org/licenses/LICENSE-2.0
rem
rem Unless required by applicable law or agreed to in writing, software
rem distributed under the License is distributed on an "AS IS" BASIS,
rem WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
rem See the License for the specific language governing permissions and
rem limitations under the License.

if "%OS%" == "Windows_NT" setlocal
rem Clear any inherited Procrun PR_* environment variables (e.g., leaked by another service script)
rem because Procrun gives PR_* environment variables precedence over command-line flags (#508).
for /f "delims==" %%V in ('set PR_ 2^>nul') do set "%%V="
rem ---------------------------------------------------------------------------
rem NT Service Install/Uninstall script
rem
rem Options
rem install                Install the service using PercussionProductionDTS as service name.
rem                        Service is installed using default settings.
rem remove                 Remove the service from the System.
rem
rem name        (optional) If the second argument is present it is considered
rem                        to be new service name
rem
rem $Id: service.bat 734543 2009-01-14 23:00:49Z markt $
rem ---------------------------------------------------------------------------

REM Setting LOG_JNI to 1 will enable debug logging
SET LOG_JNI=0

REM Setting LOG_LEVEL to debug will enable debug logging
SET LOG_LEVEL=error

set "EXIT_CODE=0"

rem Guess CATALINA_HOME from script location first, then current directory
set "CURRENT_DIR=%cd%"

set "SCRIPT_DIR=%~dp0"
if "%SCRIPT_DIR:~-1%"=="\" set "SCRIPT_DIR=%SCRIPT_DIR:~0,-1%"
if exist "%SCRIPT_DIR%\bin\tomcat9.exe" (
    set "CATALINA_HOME=%SCRIPT_DIR%"
    goto okHome
)

set "CATALINA_HOME=%cd%"
if exist "%CATALINA_HOME%\bin\tomcat9.exe" goto okHome
rem CD to the upper dir
cd ..
set "CATALINA_HOME=%cd%"
:gotHome
if exist "%CATALINA_HOME%\bin\tomcat9.exe" goto okHome
echo The tomcat9.exe was not found...
echo The CATALINA_HOME environment variable is not defined correctly.
echo This environment variable is needed to run this program
set "EXIT_CODE=1"
goto end
rem Make sure prerequisite environment variables are set
:okHome

set "CATALINA_BASE=%CATALINA_HOME%"

set "EXECUTABLE=%CATALINA_HOME%\bin\tomcat9.exe"

rem Set default Service name
set "SERVICE_NAME=PercussionProductionDTS"
set "PR_DISPLAYNAME=PercussionProductionDTS"

if "%~1" == "" goto displayUsage
if "%~2" == "" goto setServiceName
set "SERVICE_NAME=%~2"
set "PR_DISPLAYNAME=Apache Tomcat %~2"
:setServiceName
if /i "%~1" == "install" goto doInstall
if /i "%~1" == "remove" goto doRemove
if /i "%~1" == "uninstall" goto doRemove
if /i "%~1" == "delete" goto doRemove
echo Unknown parameter "%~1"
:displayUsage
echo.
echo Usage: %~nx0 install/delete [service_name]
set "EXIT_CODE=1"
goto end

:doRemove
rem Remove the service
"%EXECUTABLE%" "//DS//%SERVICE_NAME%"
if errorlevel 1 (
    echo Failed removing '%SERVICE_NAME%' service
    set "EXIT_CODE=1"
    goto end
)
echo The service '%SERVICE_NAME%' has been removed
goto end

:doInstall
cd /d "%CATALINA_HOME%"
cd ..\..
set "RX_DEPLOY_DIR=%cd%"
set "JRE_HOME=%RX_DEPLOY_DIR%\JRE"
set "JAVA_HOME=%JRE_HOME%"

rem Resolve jvm.dll across standalone JRE / JDK 11+ (bin\server) and bundled JDK 8 (jre\bin\server)
set "PR_JVM="
if exist "%JRE_HOME%\bin\server\jvm.dll" set "PR_JVM=%JRE_HOME%\bin\server\jvm.dll"
if not defined PR_JVM if exist "%JRE_HOME%\jre\bin\server\jvm.dll" set "PR_JVM=%JRE_HOME%\jre\bin\server\jvm.dll"
if not defined PR_JVM if exist "%JRE_HOME%\bin\client\jvm.dll" set "PR_JVM=%JRE_HOME%\bin\client\jvm.dll"
if not defined PR_JVM if exist "%JRE_HOME%\jre\bin\client\jvm.dll" set "PR_JVM=%JRE_HOME%\jre\bin\client\jvm.dll"
if not defined PR_JVM set "PR_JVM=auto"

rem Install the service
echo Installing the service '%SERVICE_NAME%' ...
echo Using CATALINA_HOME:    %CATALINA_HOME%
echo Using CATALINA_BASE:    %CATALINA_BASE%
echo Using JAVA_HOME:        %JRE_HOME%
echo Using RX_DEPLOY_DIR:    %RX_DEPLOY_DIR%

rem Use the environment variables as an example
rem Each command line option is prefixed with PR_

set "PR_DESCRIPTION=Percussion Delivery Tier Services For Production - Apache Tomcat Server"
set "PR_INSTALL=%EXECUTABLE%"
set "PR_LOGPATH=%CATALINA_BASE%\logs"
set "PR_LOGPREFIX=%SERVICE_NAME%"
set "PR_CLASSPATH=%CATALINA_HOME%\bin\bootstrap.jar;%CATALINA_HOME%\bin\tomcat-juli.jar;%CATALINA_BASE%\log4j2\lib\*;%CATALINA_BASE%\log4j2\conf"

echo Using JVM:              %PR_JVM%
"%EXECUTABLE%" "//IS//%SERVICE_NAME%" ^
    --LogJniMessages=%LOG_JNI% ^
    --LogLevel=%LOG_LEVEL% ^
    --StopPath="%CATALINA_HOME%\bin" ^
    --StartPath="%CATALINA_HOME%\bin" ^
    --Startup=auto ^
    --JavaHome="%JRE_HOME%" ^
    --StartClass=org.apache.catalina.startup.Bootstrap ^
    --StartMethod=main ^
    --StartParams=start ^
    --StopClass=org.apache.catalina.startup.Bootstrap ^
    --StopMethod=main ^
    --StopParams=stop
if not errorlevel 1 goto installed
echo Failed installing '%SERVICE_NAME%' service
set "EXIT_CODE=1"
goto end
:installed
rem Clear all PR_* environment variables so they cannot override //US// command-line options.
for /f "delims==" %%V in ('set PR_ 2^>nul') do set "%%V="

rem Set extra parameters
"%EXECUTABLE%" "//US//%SERVICE_NAME%" ^
    --JvmOptions "-Dcatalina.base=%CATALINA_BASE%;-Dcatalina.home=%CATALINA_HOME%;-Djava.endorsed.dirs=%CATALINA_HOME%\endorsed" ^
    --StartMode=jvm ^
    --StopMode=jvm
if errorlevel 1 (
    echo Failed configuring '%SERVICE_NAME%' service
    set "EXIT_CODE=1"
    goto end
)
rem More extra parameters
"%EXECUTABLE%" "//US//%SERVICE_NAME%" ^
    --LogPath="%CATALINA_BASE%\logs" ^
    --StdOutput=auto ^
    --StdError=auto ^
    ++JvmOptions "-Djava.net.preferIPv4Stack=true;-Djava.net.preferIPv4Addresses=true;-Djava.io.tmpdir=%CATALINA_BASE%\temp;-Djava.util.logging.manager=org.apache.logging.log4j.jul.LogManager;-Dorg.apache.logging.log4j.jul.Log4jLogger.level=OFF;-Dfile.encoding=UTF-8;-Dderby.system.home=%CATALINA_HOME%\derbydata;-Drxdeploydir=%RX_DEPLOY_DIR%;-Dhttps.protocols=TLSv1.2;-Dnet.sf.ehcache.skipUpdateCheck=true;-Dorg.apache.commons.collections.enableUnsafeSerialization=false;-XX:+IgnoreUnrecognizedVMOptions;-XX:-UseBASE64Intrinsics" ^
    --JvmMs 128 ^
    --JvmMx 1024
if errorlevel 1 (
    echo Failed configuring JVM options for '%SERVICE_NAME%' service
    set "EXIT_CODE=1"
    goto end
)
rem Ensure NT AUTHORITY\LocalService (SID S-1-5-19) can read the Tomcat installation
rem and write to runtime directories (logs, temp, work, derbydata, webapps).
rem Note: (OI)(CI) sets inheritance on directories for future files, while a separate /T grant
rem without (OI)(CI) is required for existing files whose ACL inheritance was disabled.
call :grantPermissions "%CATALINA_BASE%" RX
if errorlevel 1 goto aclFailed
for %%D in (logs temp work derbydata) do (
    if not exist "%CATALINA_BASE%\%%D" (
        mkdir "%CATALINA_BASE%\%%D"
        if errorlevel 1 (
            echo Failed creating directory "%CATALINA_BASE%\%%D"
            set "EXIT_CODE=1"
            goto end
        )
    )
    call :grantPermissions "%CATALINA_BASE%\%%D" M
    if errorlevel 1 goto aclFailed
)
if exist "%CATALINA_BASE%\webapps" (
    call :grantPermissions "%CATALINA_BASE%\webapps" M
    if errorlevel 1 goto aclFailed
)
echo The service '%SERVICE_NAME%' has been installed.
goto end

:aclFailed
echo Failed granting NT AUTHORITY\LocalService permissions under "%CATALINA_BASE%"
set "EXIT_CODE=1"
goto end

:end
cd /d "%CURRENT_DIR%"
exit /b %EXIT_CODE%

:grantPermissions
icacls "%~1" /grant "*S-1-5-19:(OI)(CI)%~2" /C /Q >nul
if errorlevel 1 exit /b 1
icacls "%~1" /grant "*S-1-5-19:%~2" /T /C /Q >nul
if errorlevel 1 exit /b 1
exit /b 0
