# Ludexandria

Ludexandria es una aplicación para guardar y organizar videojuegos. Puedes buscar
juegos, añadirlos a tu biblioteca, marcar su estado y guardar una nota personal.

## Empezar en Windows

Necesitas Java 25 o más reciente, Node.js con npm y MySQL 8. El archivo
`iniciar-ludexandria.bat` busca Maven (y ofrece descargarlo si falta) y arranca los
dos servidores.

1. Inicia MySQL 8 y asegúrate de tener la contraseña de su usuario. MySQL debe
   aceptar conexiones en `localhost:3306`.
2. Desde la carpeta raíz del proyecto, ejecuta `iniciar-ludexandria.bat` (también
   puedes abrirlo con doble clic).
3. En el primer inicio se abrirá `backend\.env` en el Bloc de notas. Completa
   `DATABASE_PASSWORD` con la contraseña de MySQL y pega tu clave copiada después de
   `GEMINI_API_KEY=`. Deja `JWT_SECRET` vacío: el script genera uno automáticamente.
   Guarda el archivo y cierra el Bloc de notas para continuar.
4. Opcionalmente, configura `VERCEL_API_KEY` en `backend\.env` para usar Vercel AI
   Gateway como respaldo si Gemini falla. El script inicia el backend y el frontend y abre <http://localhost:5173>. Deja
   abiertas sus dos ventanas de consola mientras uses la aplicación; ciérralas para
   detenerla.

`backend\.env` es local y está excluido de Git. No pegues claves de IA en el frontend ni
las compartas. Gemini es el proveedor principal; Vercel AI Gateway es opcional como
respaldo. Al arrancar, la app intenta completar hasta 80 juegos sin metadatos en dos
lotes; las búsquedas y recomendaciones posteriores también pueden llamar a la IA.

Para arrancar manualmente o configurar producción, consulta las instrucciones de
[backend](./backend/README.md) y [frontend](./frontend/README.md). Spring Boot no
carga archivos `.env` por sí solo; el `.bat` carga sus valores al iniciar el backend.
Las tablas que falten se crean al iniciar.

El backend escucha en <http://localhost:8081>. Para configurar contraseñas y
fuentes externas, consulta [la guía del backend](./backend/README.md).
La clave de Gemini se configura únicamente como variable de entorno del backend.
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

- **Steam:** al arrancar el backend importa en segundo plano su lista completa de apps
  (IDs y nombres), por lotes; no requiere clave. Steam también incluye DLC y software, y
  esa lista no proporciona géneros, plataformas ni descripciones. La lista se actualiza
  cada 30 días cuando se inicia el backend.
- **Wikipedia:** aporta información e imágenes adicionales a algunas fichas.
- **Gemini y Vercel AI Gateway:** configura `GEMINI_API_KEY` como proveedor principal y,
  opcionalmente, `VERCEL_API_KEY` para respaldo. La IA amplía la búsqueda del catálogo,
  completa metadatos y ordena recomendaciones; sus metadatos pueden ser inexactos. Steam
  y el catálogo local siguen disponibles cuando ambos proveedores fallan o no están configurados.

## Comprobar cambios

Desde `backend`, ejecuta `mvn test`. Desde `frontend`, ejecuta `npm test`,
`npm run lint` y `npm run build`. Puedes definir `VITE_API_BASE_URL` para apuntar
el frontend a una API desplegada.
