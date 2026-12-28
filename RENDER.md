# Publicar en Render

Render no usa `docker compose`. `render.yaml` crea los tres servicios juntos, en un solo proyecto:

| Servicio | Sale de | Quién lo ve |
| --- | --- | --- |
| `agroveterinaria` (pantallas) | repo del front | Internet: es la única dirección que se abre |
| `agroveterinaria-back` | este repo | Solo la red interna |
| `agroveterinaria-mysql` | carpeta `mysql` de este repo, con disco de 1 GB | Solo la red interna |

Costo aproximado (precios de diciembre de 2026): back 7 USD, base 7 USD, disco 0.25 USD al mes. Las pantallas van en el plan gratis: tras 15 minutos sin uso, la primera entrada tarda cerca de un minuto. Para evitarlo, cambia `plan: free` por `plan: 0.5c-512mb` (7 USD más).

## Primera vez

1. Sube a `main` los dos repositorios.
2. En Render conecta tu cuenta de GitHub, con acceso a los dos.
3. **New > Blueprint**, elige `agroveterinaria-backend` y acepta `render.yaml`.
4. Escribe `APP_ADMIN_USUARIO` y `APP_ADMIN_CONTRASENA`: son el primer administrador. Las demás claves las crea Render.
5. Espera a que los tres queden en *Live*. El back puede reiniciarse un par de veces mientras la base arranca.
6. Abre la dirección del servicio `agroveterinaria`.

Desde ahí, cada subida a `main` publica sola: hazlo fuera del horario de atención.

## Pasar los datos de tu computadora

Reemplaza **todo** lo que haya en Render, también los usuarios. Hazlo antes de empezar a vender ahí.

1. Saca una copia con `respaldo/respaldar.ps1`.
2. En Render, suspende `agroveterinaria-back` (Settings > Suspend).
3. Configura tu clave SSH en Render y copia el archivo. La dirección SSH está en el botón *Connect* de `agroveterinaria-mysql`:

   ```powershell
   scp -s "C:\ruta\copia.sql" DIRECCION_SSH:/var/lib/mysql/copia.sql
   ```

4. En la pestaña *Shell* de `agroveterinaria-mysql`:

   ```sh
   MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysql -uroot db_agroveterinaria < /var/lib/mysql/copia.sql && rm /var/lib/mysql/copia.sql
   ```

5. Reactiva el back.

## Copias de seguridad

`respaldar.ps1` solo copia la base de tu computadora, **no la de Render**. Render guarda copias diarias del disco, pero advierte que no sirven para recuperar una base de datos. Saca una así, en la *Shell* de `agroveterinaria-mysql`:

```sh
MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysqldump -uroot --single-transaction db_agroveterinaria > /var/lib/mysql/copia.sql
```

Descárgala desde tu computadora y luego bórrala del disco de Render:

```powershell
scp -s DIRECCION_SSH:/var/lib/mysql/copia.sql "C:\ruta\copia.sql"
```
