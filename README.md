# Kinestial: backend

API de [Kinestial](https://github.com/Comprension-del-contexto-social/kinestial-docs), la plataforma para el seguimiento cuantitativo del rango de movimiento en rehabilitación. Guarda fichas, consentimientos, sesiones de medición y conclusiones clínicas, y compara sesiones. El contrato está en `contrato-api.md` del repositorio de documentación.

Spring Boot 4 con Java 21, PostgreSQL y Flyway.

## Desarrollo

```bash
./mvnw spring-boot:test-run   # PostgreSQL embebido y datos ficticios, sin instalar nada
./mvnw test
```

Queda en `http://localhost:8080`. La web (`kinestial-frontend`) lo usa con `npm run dev`. Los datos se crean de nuevo en cada arranque.

| Persona ficticia | RUT | Rol |
|---|---|---|
| Camila Rojas | 11.111.111-1 | Especialista encargada |
| Daniela Muñoz | 22.222.222-2 | Especialista adyacente |
| Ana Torres | 33.333.333-3 | Paciente |

La contraseña de todas es `kinestial`. Existen solo con el perfil `ejemplo`.

## Con una base de datos permanente

```bash
docker compose up -d
SPRING_PROFILES_ACTIVE=ejemplo ./mvnw spring-boot:run   # sin el perfil, la base parte vacía
```

| Variable | Para qué |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Conexión a PostgreSQL |
| `COOKIE_SEGURA=true` | Cookie de sesión solo por HTTPS |

En un despliegue, el servidor va detrás de un proxy inverso con HTTPS que reciba cada petición completa antes de pasarla (en nginx, el valor por defecto de `proxy_request_buffering`). Sin eso, muchas conexiones lentas pueden ocupar todos los hilos.

## Organización

| Paquete | Contenido |
|---|---|
| `cuenta` | Cuentas, vínculos, credenciales y acceso |
| `paciente` | Fichas, consentimiento, configuración clínica, permisos y registro de accesos |
| `sesion` | Sesiones de medición y sus series, en el esquema `movimiento`, sin datos que identifiquen a la persona |
| `evolucion` | Comparación entre sesiones |
| `conclusion`, `panel` | Conclusiones clínicas y lo que ve el paciente |
| `ejemplo` | Datos ficticios |
