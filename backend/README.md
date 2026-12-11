# Backend: API y datos

El backend es el servidor de Ludexandria. Recibe peticiones del frontend, comprueba
la sesión del usuario, aplica las reglas y lee o guarda información en MySQL.

## Iniciar en Windows

Necesitas Java 25 LTS o más reciente, Maven y MySQL 8. Inicia MySQL y, desde una terminal en `backend`,
ejecuta:

```powershell
$dbPassword = Read-Host "Contraseña de MySQL" -AsSecureString
$env:DATABASE_PASSWORD = [System.Net.NetworkCredential]::new("", $dbPassword).Password
$jwtSecret = Read-Host "JWT_SECRET (32 caracteres o más)" -AsSecureString
$env:JWT_SECRET = [System.Net.NetworkCredential]::new("", $jwtSecret).Password
$geminiKey = Read-Host "GEMINI_API_KEY (pulsa Enter si no la usas)" -AsSecureString
$env:GEMINI_API_KEY = [System.Net.NetworkCredential]::new("", $geminiKey).Password
<<<<<<< HEAD
=======
$rawgKey = Read-Host "RAWG_API_KEY (pulsa Enter si no la usas)" -AsSecureString
$env:RAWG_API_KEY = [System.Net.NetworkCredential]::new("", $rawgKey).Password
>>>>>>> parent of 2f00c16 (Merge branch 'master' of https://github.com/Charlie-cb8e00/Ludexandria)
mvn spring-boot:run
```

La API estará en <http://localhost:8081> y su documentación interactiva en
<http://localhost:8081/swagger-ui.html>.

Para arrancar el frontend, sigue [su guía](../frontend/README.md).

## Configuración

Los valores de desarrollo están en
[`src/main/resources/application.properties`](./src/main/resources/application.properties).
Por defecto, MySQL usa `localhost` y el usuario `root`. La app crea la base `ludexandria`
y las tablas que falten; no borra los datos existentes. La contraseña de MySQL y el
secreto JWT son obligatorios y deben cargarse en variables de entorno.

En desarrollo local, las variables de referencia están en [`.env.example`](./.env.example);
Spring Boot no carga `.env` automáticamente. En un servidor, activa el perfil `prod`
(`SPRING_PROFILES_ACTIVE=prod`): `DATABASE_URL`, `DATABASE_USERNAME`,
`DATABASE_PASSWORD`, `JWT_SECRET` y `CORS_ALLOWED_ORIGINS` son obligatorios y el
arranque falla si falta alguno. No uses los valores locales de `application.properties`
en producción. Las variables principales son:

| Variable | Qué cambia |
|---|---|
| `DATABASE_URL` | Dirección de MySQL |
| `DATABASE_USERNAME` | Usuario de MySQL; por defecto, `root` |
| `DATABASE_PASSWORD` | Contraseña de MySQL; obligatoria en perfil `prod` |
| `JWT_SECRET` | Clave privada para sesiones; obligatoria en todos los perfiles, 32 caracteres o más |
| `CORS_ALLOWED_ORIGINS` | Dirección del frontend permitida |
| `SERVER_PORT` | Puerto de la API; por defecto, `8081` |
| `JWT_EXPIRATION_MS` | Duración de sesión en milisegundos; por defecto, 24 horas |
| `GEMINI_API_KEY` | Clave de Gemini; opcional, necesaria para recomendaciones con IA |
| `GEMINI_MODEL` | Modelo de Gemini; por defecto, `gemini-4-neon` |
| `GEMINI_DAILY_TOKEN_LIMIT` | Límite diario por usuario; por defecto, 20 000 tokens |
<<<<<<< HEAD
=======
| `RAWG_API_KEY` | Clave opcional de [RAWG](https://rawg.io/apidocs) para buscar juegos y obtener metadatos |
>>>>>>> parent of 2f00c16 (Merge branch 'master' of https://github.com/Charlie-cb8e00/Ludexandria)

No guardes estas variables en el repositorio ni reutilices valores de desarrollo en
producción.

El identificador predeterminado `gemini-4-neon` está documentado en el [catálogo oficial
de modelos Gemini](https://ai.google.dev/gemini-api/docs/models). El endpoint demo
`POST /api/juegos/demo` sólo se registra con el perfil `dev`.

## Fuentes de juegos

- Steam se consulta al buscar y no necesita una clave.
<<<<<<< HEAD
- Al arrancar, el backend importa en segundo plano la lista completa de aplicaciones
  publicada por Steam y la actualiza cada 30 días. Guarda IDs y nombres en lotes; la lista
  puede incluir DLC y software, y no contiene detalles como géneros o plataformas. Esta
  importación usa Steam directamente y no consume tokens de Gemini.
- Gemini puede generar títulos, plataformas y géneros al buscar; esos metadatos pueden
  ser inexactos y no incluyen portadas ni valoraciones. Steam aporta sus propios detalles
  y portadas cuando están disponibles.
=======
>>>>>>> parent of 2f00c16 (Merge branch 'master' of https://github.com/Charlie-cb8e00/Ludexandria)
- La búsqueda admite coincidencias parciales y no distingue entre mayúsculas y minúsculas.
- Los resultados de Steam se pueden añadir desde su ficha; la biblioteca completa se
  descarga como CSV desde «Mi biblioteca» (`GET /api/biblioteca/exportar`).
- RAWG es opcional; requiere una clave de API de una cuenta de RAWG. No requiere
  Twitch. Solicítala desde [la página de RAWG API](https://rawg.io/apidocs) y
  configúrala en el backend como `RAWG_API_KEY`; no la compartas ni la pongas en React.
- Las consultas externas tienen un máximo de 3 segundos para conectar y 8 para
  recibir respuesta. Si una fuente falla o excede el tiempo, se muestran avisos y
  se continúa con los resultados locales.
- No se descargan catálogos completos.

Las recomendaciones actuales combinan juegos pendientes o en curso del usuario con
títulos del catálogo que aún no tiene. Las búsquedas de RAWG y Steam guardan plataformas
y géneros/etiquetas. La plataforma seleccionada se aplica como filtro estricto y el
ánimo se contrasta con esas etiquetas, tanto con Gemini como en modo local. Para
completar los datos de juegos ya guardados, configura `RAWG_API_KEY`, reinicia el
backend y vuelve a buscar esos juegos. Si no hay metadatos suficientes, no se muestran
resultados sin verificar y aparece un aviso. Sin clave de Gemini o si Gemini falla, la
selección local usa esos mismos filtros. No se envían datos personales del usuario.
El catálogo popular local y las búsquedas guardadas no contienen todos los juegos de Steam.

La clave sólo se lee en el backend y debe configurarse antes de ejecutar
`mvn spring-boot:run`. El backend la envía a Gemini en la cabecera
`x-goog-api-key`, nunca en la URL. No la pongas en React ni en archivos del
repositorio. Si se publicó o compartió por accidente, revócala y genera otra.

## Cómo encontrar el código

Piensa en una petición como una cadena:

```text
Controller → Service → DAO → MySQL
```

- `controller`: direcciones de la API y datos de entrada/salida.
- `service`: decisiones y reglas de la aplicación.
- `dao`: consultas SQL para guardar y leer datos.
- `model`: objetos principales, como `Juego` y `BibliotecaItem`.
- `dto`: formatos de petición y respuesta.
- `security`: inicio de sesión con JWT y permisos.
- `exception`: errores devueltos por la API.
- `src/main/resources/schema.sql`: tablas de la base de datos.

Ejemplo: la pantalla de búsqueda llama a `/api/juegos/buscar`; `JuegoController` recibe
la petición, `JuegoService` combina las fuentes y `JuegoDao` guarda los resultados.

## Direcciones más usadas

Todas requieren iniciar sesión, salvo registro, acceso y documentación Swagger.

| Método | Dirección | Uso |
|---|---|---|
| `POST` | `/api/auth/registro` | Crear cuenta |
| `POST` | `/api/auth/login` | Iniciar sesión |
| `GET` | `/api/juegos/buscar?q=Hades` | Buscar juegos |
| `GET` | `/api/juegos/{id}` | Ver ficha de un juego |
| `GET` | `/api/biblioteca` | Ver mi biblioteca |
| `GET` | `/api/biblioteca/pagina?page=0&size=12` | Cargar una página de la biblioteca |
| `GET` | `/api/biblioteca/juego/{idJuego}` | Ver mi estado y nota de un juego |
| `POST` | `/api/biblioteca` | Añadir un juego |
| `POST` | `/api/biblioteca/populares` | Añadir la selección de 50 juegos |
| `PUT` | `/api/biblioteca/{id}` | Cambiar estado, nota u horas |
| `DELETE` | `/api/biblioteca/{id}` | Quitar un juego |
| `POST` | `/api/importaciones` | Importar un archivo CSV |
| `POST` | `/api/recomendaciones` | Recomendar pendientes y juegos que faltan en la biblioteca |

La consulta de biblioteca por juego responde `204` si el usuario aún no lo ha añadido.
La búsqueda de juegos acepta `page` y `size` (máximo 50) y devuelve `juegos`,
`advertencias` y metadatos de paginación. `/api/biblioteca/pagina` devuelve
`content` y los mismos metadatos; ambas rutas empiezan en la página `0`.
Las direcciones `/api/admin/...` requieren el rol de administrador.
Las rutas de administración permiten listar usuarios, cambiar roles y consultar
estadísticas de uso.

## Formato del CSV

La importación admite archivos de hasta 5 MB y 10 000 filas de datos. Se aceptan
los tipos `text/csv` y `application/vnd.ms-excel`. La cabecera es opcional y el
orden de las columnas es:

```csv
nombre,plataforma,estado,nota,horas
Hades,PC,pendiente,9,12.5
Celeste,Switch,completado,10,8
```

Estados permitidos: `pendiente`, `jugando`, `completado` y `abandonado`.

## Pruebas

```powershell
mvn test
```

La configuración de pruebas activa el modo experimental de Byte Buddy para que
también puedan ejecutarse en Java 27:

```powershell
mvn test
```
