# Ludexandria

Ludexandria es una aplicación para guardar y organizar videojuegos. Puedes buscar
juegos, añadirlos a tu biblioteca, marcar su estado y guardar una nota personal.

## Empezar en Windows

Necesitas Java 25 LTS o más reciente, Maven, Node.js con npm y MySQL 8.

<<<<<<< HEAD
1. Inicia MySQL 8 y asegúrate de tener la contraseña de su usuario. MySQL debe
   aceptar conexiones en `localhost:3306`.
2. Desde la carpeta raíz del proyecto, ejecuta `iniciar-ludexandria.bat` (también
   puedes abrirlo con doble clic).
3. En el primer inicio se abrirá `backend\.env` en el Bloc de notas. Completa
   `DATABASE_PASSWORD` con la contraseña de MySQL y pega tu clave copiada después de
   `GEMINI_API_KEY=`. Deja `JWT_SECRET` vacío: el script genera uno automáticamente.
   Guarda el archivo y cierra el Bloc de notas para continuar.
4. El script inicia el backend y el frontend y abre <http://localhost:5173>. Deja
   abiertas sus dos ventanas de consola mientras uses la aplicación; ciérralas para
   detenerla.

`backend\.env` es local y está excluido de Git. No pegues la clave de Gemini en el
frontend ni la compartas; Gemini se usa para las recomendaciones y, sin clave, la
aplicación conserva su recomendador local.
=======
1. Inicia MySQL 8 y asegúrate de que el usuario configurado puede crear/usar la base
   de datos `ludexandria`.
2. Desde una terminal PowerShell, configura `DATABASE_PASSWORD` y un `JWT_SECRET`
   privado de al menos 32 caracteres. Para producción, usa el perfil `prod` y define
   también `DATABASE_URL`, `DATABASE_USERNAME` y `CORS_ALLOWED_ORIGINS`. Puedes
   consultar las variables en [backend/.env.example](./backend/.env.example); Spring
   Boot no carga ese archivo automáticamente.
3. Abre una terminal en `backend` y ejecuta:

   ```powershell
   $env:DATABASE_PASSWORD = Read-Host "Contraseña de MySQL"
   $env:JWT_SECRET = Read-Host "JWT_SECRET (32 caracteres o más)"
   mvn spring-boot:run
   ```
>>>>>>> parent of 2f00c16 (Merge branch 'master' of https://github.com/Charlie-cb8e00/Ludexandria)

   Para producción: `$env:SPRING_PROFILES_ACTIVE = "prod"` antes de arrancar.
   Las tablas que falten se crean al iniciar el backend.
4. Abre otra terminal en `frontend` y ejecuta:

   ```powershell
   Copy-Item .env.example .env.local
   npm ci
   npm run dev
   ```

5. Abre <http://localhost:5173> y crea una cuenta.

El backend escucha en <http://localhost:8081>. Para configurar contraseñas y
fuentes externas, consulta [la guía del backend](./backend/README.md).
Las claves opcionales de Gemini y RAWG se configuran únicamente como variables de
entorno del backend.
En «Buscar juegos» puedes buscar por una parte del nombre y añadir los resultados
de Steam a tu biblioteca. En «Mi biblioteca», usa «Exportar biblioteca a CSV» para
descargar todos tus juegos.

## Cómo se conectan las piezas

```text
Tu navegador
    ↓
Frontend React: muestra las páginas y envía peticiones
    ↓
API Spring Boot: comprueba la sesión y aplica las reglas
    ↓
MySQL: guarda usuarios, juegos y bibliotecas
```

El frontend envía las peticiones desde `frontend/src/api/client.js`. En el backend,
las rutas están en `controller`, las reglas en `service` y el acceso a MySQL en `dao`.

## Dónde encontrar cada cosa

| Carpeta | Qué contiene |
|---|---|
| `frontend/src/pages` | Pantallas: inicio, búsqueda, biblioteca y fichas |
| `frontend/src/components` | Piezas reutilizables, como las tarjetas |
| `frontend/src/api` | Conexión del frontend con el backend |
| `backend/src/main/java/.../controller` | Direcciones de la API |
| `backend/src/main/java/.../service` | Reglas de la aplicación |
| `backend/src/main/java/.../dao` | Consultas y cambios en MySQL |
| `backend/src/main/resources/schema.sql` | Tablas de la base de datos |

Cada parte tiene una guía propia: [frontend](./frontend/README.md) y
[backend](./backend/README.md).

## Catálogos externos

- **Steam:** búsquedas y portadas; no requiere una clave, pero sí conexión a Internet.
- **RAWG:** opcional. Para usarlo, configura `RAWG_API_KEY` como explica la guía del
  backend. No requiere una cuenta de Twitch.
- **Wikipedia:** aporta información e imágenes adicionales a algunas fichas.
<<<<<<< HEAD
- **Gemini:** opcional; configura `GEMINI_API_KEY` sólo en el backend para ampliar la
  búsqueda del catálogo y ordenar recomendaciones por tiempo, plataforma y ánimo. Los
  metadatos de búsqueda son generados por IA y pueden ser inexactos; Steam y el catálogo
  local siguen disponibles sin la clave.
=======
- **Gemini:** opcional; configura `GEMINI_API_KEY` sólo en el backend para ordenar
  recomendaciones por tiempo, plataforma y ánimo. Sin clave, se usa el recomendador local.
>>>>>>> parent of 2f00c16 (Merge branch 'master' of https://github.com/Charlie-cb8e00/Ludexandria)

## Comprobar cambios

Desde `backend`, ejecuta `mvn test`. Desde `frontend`, ejecuta `npm test`,
`npm run lint` y `npm run build`. Puedes definir `VITE_API_BASE_URL` para apuntar
el frontend a una API desplegada.
