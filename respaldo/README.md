# Copias de seguridad

- `respaldar.ps1` guarda la base en `C:\Users\<usuario>\agroveterinaria\respaldos` y repite la copia en `D:\RespaldosAgroveterinaria`. Conserva 60 días.
- `programar.ps1` la deja programada en Windows, todos los días a la 1 p. m. y a las 8 p. m. Docker Desktop tiene que estar abierto.
- Si una copia falla, aparece `EL-ULTIMO-RESPALDO-FALLO.txt` en la carpeta, con el motivo. Desaparece con la siguiente copia buena.

## Recuperar una copia

Reemplaza **todo** lo que hay en la base. Antes, apaga el back y ejecuta `respaldar.ps1` para guardar el estado actual. En PowerShell:

```powershell
docker cp "C:\ruta\agroveterinaria_AAAA-MM-DD_HHMM.sql" agroveterinaria-mysql:/tmp/recuperar.sql
docker exec agroveterinaria-mysql sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysql -uroot db_agroveterinaria < /tmp/recuperar.sql'
```

C: y D: son el mismo disco: para no perder todo si se daña, copia la carpeta de vez en cuando a un USB o a la nube.
