# Frontend

Esta carpeta contiene las pantallas que ves en el navegador. Está hecho con React
y Vite; obtiene y guarda datos mediante la API de Spring Boot.

## Iniciar

Desde una terminal en `frontend`:

```powershell
npm ci
npm run dev
```

Abre <http://localhost:5173>. El backend debe estar activo en
<http://localhost:8081>.

## Comandos útiles

| Comando | Para qué sirve |
|---|---|
| `npm run dev` | Inicia la app para trabajar en local |
| `npm test` | Ejecuta pruebas automatizadas de interfaz |
| `npm run lint` | Busca errores de estilo y problemas comunes |
| `npm run build` | Prepara los archivos para publicar |
| `npm run preview` | Muestra la versión preparada para publicar |

## Cómo está organizado

- `src/pages`: una pantalla por sección, como biblioteca o búsqueda.
- `src/components`: elementos que se reutilizan en varias pantallas.
- `src/api/client.js`: dirección del backend y envío automático del token de sesión.
- `src/App.jsx`: direcciones de las pantallas y páginas que requieren iniciar sesión.
- `src/index.css` y `src/App.css`: estilos.
- `public`: imágenes y archivos servidos tal cual.

Para apuntar a otro backend, define `VITE_API_BASE_URL` antes de compilar; por
ejemplo, `https://api.ejemplo.com/api`. Si no se define, se usa
`http://localhost:8081/api`. Puedes copiar `.env.example` como `.env.local` para
configurar la dirección en desarrollo.

Para entender una petición, busca la pantalla que la inicia y sigue la llamada a
`api.get`, `api.post` o `api.put`. El cliente añade el token automáticamente.
La dirección de la API está al principio de `src/api/client.js`; por defecto es
`http://localhost:8081/api`.

Para comprobar la interfaz, ejecuta `npm test`; `npm run lint` revisa el código y
`npm run build` prepara los archivos para publicar.

## Pantallas

`/login`, `/register`, `/`, `/buscar`, `/biblioteca`, `/juegos/:id`, `/importar`,
`/asistente`, `/perfil` y `/admin`.

La búsqueda usa Steam y, si está configurado, Gemini. Al iniciar el backend, se importa
en segundo plano la lista completa de Steam (IDs y nombres), sin clave y sin consumir
tokens Gemini. Las fichas pueden consultar Wikipedia para completar la información.

## Pendiente y mejoras futuras

### Limitaciones actuales

- El catálogo de Steam se importa al iniciar el backend y se actualiza cada 30 días. La
  lista puede incluir DLC y software y no aporta géneros, plataformas ni descripciones;
  GOG todavía no está integrado.
- Gemini puede generar resultados y metadatos de búsqueda, que pueden ser inexactos y no
  incluyen portadas. Las portadas remotas de Steam dependen de la conexión del usuario;
  si falta una portada o falla al cargar, se muestra `public/cover-placeholder.svg`.
- El asistente combina juegos pendientes o en curso con juegos del catálogo local que aún no
  tiene, hasta cinco recomendaciones. La plataforma se filtra estrictamente y el ánimo
  se contrasta con los géneros y etiquetas guardados desde Gemini/Steam. Antes de filtrar,
  Gemini intenta completar en lote los metadatos de hasta 40 juegos guardados; si no puede
  verificarlos, el asistente avisa y no muestra resultados sin verificar. Sin Gemini, el
  modo local aplica los mismos filtros sobre los metadatos disponibles.

### Optimizaciones que podemos abordar después

1. Ampliar las pruebas de interfaz para verificar errores de carga y reemplazo de
   portadas que no estén disponibles.
2. Medir las consultas lentas y añadir índices en la base de datos solo donde las
   mediciones demuestren que hacen falta.
3. Completar la revisión de accesibilidad y comprobar el contraste de colores.

La clave de Gemini se configura sólo en el backend; no la incluyas en el frontend ni
en archivos versionados. El backend envía preferencias y datos mínimos del catálogo,
valida que las selecciones de Gemini pertenezcan a los juegos permitidos y mantiene
una alternativa local si la API no está disponible.
