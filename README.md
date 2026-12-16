# PETSALUD

Desde la raíz del repositorio, con Java 17+ y Docker en ejecución:

```bash
docker build -t petsalud-db ./db_petsalud
docker run -d --name petsalud-db -p 127.0.0.1:3306:3306 petsalud-db
```

Para iniciar el backend principal cuando MySQL esté listo:

```bash
sh ./mvnw spring-boot:run
```

## Sucursales y disponibilidad

En el backend principal, usa HTTP Basic para consultar `GET /api/sucursales` y `GET /api/sucursales/{id}/disponibilidad?veterinarioId=1&fecha=AAAA-MM-DD`.

Como `ADMIN`, antes de cada POST obtén la cookie y el token en `GET /api/sucursales/csrf`. Envía ambos con el nombre de encabezado indicado en `headerName` para el token. Envía `nombre`, `direccion`, `comuna` y `region` a `/api/sucursales`, o `veterinarioId` e `inicio` a `/api/sucursales/{id}/disponibilidad`. Los bloques duran 30 minutos y se expresan en hora de Santiago, por ejemplo `2027-01-15T09:00:00`.

## Reserva de citas

Escoge un bloque publicado y envía `POST /api/citas` con `mascotaId`, `veterinarioId`, `fechaHora` y `motivo` como parámetros. Puedes enviar `sucursalId` para confirmar la sucursal. Usa HTTP Basic y obtén la cookie y el token CSRF en `GET /api/citas/csrf` antes de cada escritura. Si el horario está ocupado o no está habilitado, la API devuelve `409`. Para cancelar la cita, usa `PUT /api/citas/{id}/estado?estado=Cancelada`.

## Expedientes médicos

Consulta el historial en `GET /api/expedientes/mascota/{mascotaId}` con HTTP Basic. Un cliente solo puede consultar el de sus mascotas.

Para registrar una atención, envía `POST /api/expedientes?mascotaId=1&veterinarioId=2`. Usa `PUT /api/expedientes/{id}` para reemplazar los datos clínicos. Envía los campos `descripcion`, `diagnostico`, `tratamiento`, `vacunaciones` y `resultadosLaboratorio`. Los campos opcionales `fechaProximoControl`, `fechaProximaVacuna` y `fechaProximaDesparasitacion` usan `AAAA-MM-DD`.

El autor veterinario o un administrador puede editar la atención. Antes de escribir, obtén la cookie y el token CSRF en `GET /api/citas/csrf`.

## Stock por sucursal

Consulta `GET /api/sucursales/{sucursalId}/stock` con HTTP Basic. Añade `?cantidad=5` para ver existencias inferiores a cinco unidades, o `/{productoId}` para consultar un producto. Como `ADMIN`, fija la cantidad con `PUT /api/sucursales/{sucursalId}/stock/{productoId}` y el JSON `{"cantidad": 10}`. Obtén antes la cookie y el token CSRF en `GET /api/sucursales/csrf`.

## Ventas

Envía `POST /api/ventas?usuarioId=1&sucursalId=1` con un arreglo de identificadores de productos, por ejemplo `[2, 2, 3]`. Cada aparición equivale a una unidad. Usa HTTP Basic y obtén la cookie y el token CSRF en `GET /api/citas/csrf`. Si falta stock en esa sucursal, la API devuelve `409` sin registrar la venta ni descontar unidades.

Para vender servicios, registra el catálogo con `POST /api/servicios` como `ADMIN` y envía `nombre` y `precio` en JSON. Añade `&servicioId=1&servicioId=2` a la venta. Envía `[]` como cuerpo si solo vendes servicios. Consulta el catálogo con `GET /api/servicios`.

## Reportes de compra

Como `ADMIN`, consulta `GET /api/reportes/ventas?sucursalId=1&desde=AAAA-MM-DD&hasta=AAAA-MM-DD`. Ambas fechas se incluyen. El reporte ordena productos y servicios por unidades vendidas y muestra la cantidad de compras y el monto total de cada día con ventas.

## Reposición de stock

Como `ADMIN`, crea un proveedor con `POST /api/proveedores` y el JSON `{"nombre": "Distribuidora veterinaria"}`. Para un producto con stock registrado, configura `PUT /api/sucursales/{sucursalId}/stock/{productoId}/reposicion` con `{"proveedorId": 1, "umbral": 5, "cantidadPedido": 10}`.

Consulta `GET /api/sucursales/{sucursalId}/pedidos-proveedor`. Se genera un pedido pendiente cuando la existencia queda por debajo del umbral. Confirma su recepción con `PUT /api/sucursales/{sucursalId}/pedidos-proveedor/{pedidoId}/recepcion` para sumar las unidades. Usa HTTP Basic y, antes de escribir, obtén la cookie y el token en `GET /api/sucursales/csrf`.

## Fidelización

Cada venta confirmada a un cliente abona un punto por cada $1.000 completos, incluidos los servicios vendidos. Consulta `GET /api/recompensas/usuario/{id}/saldo` para ver los puntos y `GET /api/recompensas/usuario/{id}` para ver los movimientos. Usa HTTP Basic como titular o `ADMIN`.

## Recordatorios de salud

A las 09:00 (hora de Santiago), el backend revisa las fechas de control, vacunación y desparasitación de hoy y los próximos tres días. Consulta los avisos con HTTP Basic en `GET /api/notificaciones/usuario/{id}/no-leidas`. Para marcar un aviso como leído, usa `PUT /api/notificaciones/{id}/leida` con la cookie y el token de `GET /api/citas/csrf`.

## Avisos para clientes

Como `ADMIN`, envía `POST /api/notificaciones/usuario/{id}` para publicar a un cliente o `POST /api/notificaciones/clientes` para publicar a todos. Envía `tipo` (`PROMOCION`, `ADOPCION` o `EVENTO`) y `mensaje` en JSON. Usa HTTP Basic y obtén la cookie y el token CSRF en `GET /api/citas/csrf`. Los clientes reciben el aviso en su bandeja de notificaciones.

## Identidad y perfiles

Con MySQL en ejecución, estos comandos inician un solo servicio para usuarios y mascotas en el puerto 8081. No hace falta iniciar el backend principal.

```bash
sh ./mvnw -f identidad/pom.xml package
export PETSALUD_JWT_SECRET="$(openssl rand -base64 32)"
java -jar identidad/target/identidad-0.0.1-SNAPSHOT.jar \
  --spring.config.additional-location=file:./src/main/resources/application.properties
```

Registra un cliente en `POST /api/usuarios/registro` e inicia sesión en `POST /api/login`. Ambos reciben `email` y `password` en JSON. Usa el `token` de la respuesta como `Authorization: Bearer <token>`.

- **ADMIN** puede listar y eliminar usuarios, editar perfiles y gestionar mascotas.
- **CLIENTE** puede consultar y editar su perfil y gestionar sus propias mascotas.
- **VETERINARIO** puede consultar perfiles individuales y mascotas.

## OpenAPI y HATEOAS

Abre Swagger UI en [backend principal](http://127.0.0.1:8080/swagger-ui.html) o [Identidad](http://127.0.0.1:8081/swagger-ui.html). Cada aplicación publica su contrato en `/v3/api-docs` (JSON) y `/v3/api-docs.yaml` (YAML).

En el backend principal, autoriza con HTTP Basic. Para escrituras, ejecuta primero `GET /api/citas/csrf`, conserva la cookie y autoriza `csrfToken` con el token de la respuesta. En Identidad, usa el JWT de `POST /api/login`.

Envía `Accept: application/hal+json` al consultar una cita, un expediente, una venta, una existencia, una notificación, un usuario o una mascota por ID. Sigue los enlaces de `_links` con las credenciales de la API.

## Pruebas

```bash
sh ./mvnw test
sh ./mvnw -f identidad/pom.xml test
```

Para medir la cobertura con JaCoCo, ejecuta:

```bash
sh ./mvnw clean verify
sh ./mvnw -f identidad/pom.xml clean verify
```

Abre el informe HTML del [backend principal](target/site/jacoco/index.html) o de [Identidad](identidad/target/site/jacoco/index.html). Cada carpeta de informe incluye también `jacoco.xml` y `jacoco.csv`.

Importa la [colección clínica del EFT](postman/flujo-clinico-eft.postman_collection.json) y ejecútala en orden contra una base de demostración. Completa sus variables de administrador y veterinario. Para comprobar el recordatorio durante la ejecución, inicia el backend con `PETSALUD_RECORDATORIOS_CRON='*/2 * * * * *' sh ./mvnw spring-boot:run`.

Importa la [colección comercial del EFT](postman/flujo-comercial-eft.postman_collection.json), completa las variables del administrador y ejecútala en orden contra una base de demostración. Verifica la venta, el stock, la reposición, los puntos y el reporte por sucursal.
