@echo off
REM flyway_baseline.bat — Baseline manual de Flyway (solo host central).
REM Uso: flyway_baseline.bat [HOST] [BASE]
REM   HOST default 192.168.1.4   BASE default dbTag
REM Requiere POSTGRES_PASSWORD y Flyway CLI o el plugin Maven (flyway-maven-plugin).
REM Nota: la app ya hace baseline automático en V46 al arrancar como host central.
setlocal
set HOST=%~1
if "%HOST%"=="" set HOST=192.168.1.4
set BASE=%~2
if "%BASE%"=="" set BASE=dbTag
if "%POSTGRES_PASSWORD%"=="" (
  echo ADVERTENCIA: POSTGRES_PASSWORD no definido.
  echo Defina: set POSTGRES_PASSWORD=su_postgres
  echo O configure en Vendex: Administracion ^> Postgres migrador
)
echo Baseline Flyway en %HOST% %BASE% V46...
where flyway >nul 2>&1
if %errorlevel%==0 (
  flyway -url=jdbc:postgresql://%HOST%:5432/%BASE% -user=postgres -password=%POSTGRES_PASSWORD% -locations=filesystem:src/main/resources/db/migration baseline -baselineVersion=46 -baselineDescription="pre-flyway referencia V46"
) else (
  echo flyway CLI no encontrado, usando mvn:
  mvn -q -Dflyway.url=jdbc:postgresql://%HOST%:5432/%BASE% -Dflyway.user=postgres -Dflyway.password=%POSTGRES_PASSWORD% -Dflyway.locations=filesystem:src/main/resources/db/migration flyway:baseline -Dflyway.baselineVersion=46 -Dflyway.baselineDescription="pre-flyway referencia V46"
)
if %errorlevel%==0 (
  echo Baseline OK. Reinicie Vendex para migrar V47..Vn.
) else (
  echo Baseline fallo. Verifique POSTGRES_PASSWORD, la IP/base y que V1__baseline.sql exista.
)
