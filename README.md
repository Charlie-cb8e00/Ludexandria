# Ludexandria

Ludexandria es una aplicación para guardar y organizar videojuegos. Puedes buscar
juegos, añadirlos a tu biblioteca, marcar su estado y guardar una nota personal.

## Empezar en Windows

Necesitas Java 25 LTS o más reciente, Maven, Node.js con npm y MySQL 8.

1. Inicia el servidor de MySQL. El usuario predeterminado es `root`; configura su
   contraseña en `DATABASE_PASSWORD` como se explica en la guía del backend. La base
   de datos `ludexandria` y sus tablas se crean al arrancar el backend.
2. Abre una terminal en la carpeta `backend` y ejecuta:

   ```powershell
   mvn spring-boot:run
   ```

3. Abre otra terminal en `frontend` y ejecuta:

   ```powershell
   npm ci
   npm run dev
   ```

4. Abre <http://localhost:5173> y crea una cuenta.

El backend escucha en <http://localhost:8080>. Para configurar contraseñas y
fuentes externas, consulta [la guía del backend](./backend/README.md).
El backend requiere `DATABASE_PASSWORD` y `JWT_SECRET` en su terminal; la guía explica
cómo configurarlos sin guardarlos en el repositorio.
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
- **IGDB:** opcional. Para usarlo, configura las credenciales de Twitch que explica
  la guía del backend.
- **Wikipedia:** aporta información e imágenes adicionales a algunas fichas.
- **Gemini:** opcional; configura `GEMINI_API_KEY` sólo en el backend para ordenar
  recomendaciones por tiempo, plataforma y ánimo. Sin clave, se usa el recomendador local.

## Comprobar cambios

Desde `backend`, ejecuta `mvn test`. Desde `frontend`, ejecuta `npm test`,
`npm run lint` y `npm run build`. Puedes definir `VITE_API_BASE_URL` para apuntar
el frontend a una API desplegada.
