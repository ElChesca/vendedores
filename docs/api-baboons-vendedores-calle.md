# API Baboons para vendedores en la calle

Estado: endpoints del MVP integrados en Baboons mediante el PR #427, ya mergeado; el SQL de `migrations/vendedores_calle_mvp.sql` fue ejecutado en Neon. Todas las rutas usan JWT Baboons y el prefijo `/api`.

Base de la app en produccion: `https://distri.baboons.com.ar/api/negocios/{negocio_id}`. La variante Android de testing (flavor Gradle `qa`, `applicationId` `com.baboons.vendedorescalle.testing`) usa el mismo contrato en `https://testing.baboons.com.ar/api/negocios/{negocio_id}`. Enviar `Authorization: Bearer <jwt_token>` y `Content-Type: application/json`.

## Endpoints

| Metodo | Ruta | Acceso | Funcion |
|---|---|---|---|
| `GET` | `/vendedores-calle/jornada/actual?fecha=YYYY-MM-DD` | Vendedor | Jornada, zona y mensajes obligatorios pendientes. |
| `POST` | `/vendedores-calle/jornada/iniciar` | Vendedor | Abre jornada para `fecha` (opcional; por defecto hoy). |
| `POST` | `/vendedores-calle/jornada/cerrar` | Vendedor | Cierra jornada para `fecha`. |
| `GET` | `/vendedores-calle/mensajes?fecha=YYYY-MM-DD` | Vendedor/Admin | Vendedor recibe sus mensajes; admin obtiene mensajes del negocio y cantidad de respuestas. |
| `POST` | `/vendedores-calle/mensajes` | Admin | Crea mensaje global o dirigido por `vendedor_id`; acepta `idempotency_key`. |
| `POST` | `/vendedores-calle/mensajes/{mensaje_id}/respuesta` | Vendedor | Registra `aceptado` y `respuesta`. |
| `GET` | `/vendedores-calle/mensajes/{mensaje_id}/respuestas` | Admin | Consulta feedback y acuses por vendedor. |
| `PUT` | `/vendedores-calle/asignaciones/{vendedor_id}/{fecha}` | Admin | Asigna `zona_id` para una fecha. |
| `GET` | `/vendedores-calle/clientes-proyectables?fecha=YYYY-MM-DD` | Vendedor | Devuelve clientes activos de la zona y dia con visita habilitada. |
| `GET` | `/vendedores-calle/clientes-buscar?q=...` | Vendedor | Busca clientes activos del negocio por nombre, direccion o telefono (minimo 2 caracteres). Se usa para agregar excepciones fuera de zona. |
| `GET` | `/vendedores-calle/proyectado?fecha=YYYY-MM-DD` | Vendedor | Consulta los renglones proyectados. Puede traer `prospectos_visitados`: lista de `{visita_id, lead_id, nombre, visitado_en, latitud, longitud}` con los potenciales registrados como visita ese dia (si no viene, la app lo toma como vacio). |
| `PUT` | `/vendedores-calle/proyectado` | Vendedor | Guarda `fecha` e `items: [{cliente_id, importe_estimado}]`. Requiere jornada abierta y aceptar mensajes obligatorios. |
| `POST` | `/vendedores-calle/proyectado/excepciones` | Vendedor | Agrega `fecha`, `cliente_id` y `motivo` para cliente fuera de zona. La busqueda de esos clientes es `GET /vendedores-calle/clientes-buscar`. |
| `POST` | `/vendedores-calle/visitas` | Vendedor | Registra `fecha`, `proyectado_id`, `cliente_id`, `resultado`, `observaciones` e `idempotency_key`. Responde `id` de la visita. |
| `GET` | `/vendedores-calle/clientes/{cliente_id}/ficha` | Vendedor | Ficha para verificar: `cliente_id`, `nombre`, `odoo_partner_id`, `telefono`, `email`, `direccion`, `dni`, `tipo_documento`, `ciudad`, `codigo_postal`, `latitud`, `longitud` y `ultima_verificacion` (`id`, `estado`, `creado_en`) o `null`. 404 si el cliente no es del negocio: la app arma la pantalla con los datos locales. 503 si falta la tabla: mensaje claro y los datos locales. |
| `POST` | `/vendedores-calle/clientes/{cliente_id}/verificacion` | Vendedor | Propone corrección. `idempotency_key` es obligatorio. Latitud y longitud van juntas. Tiene que venir al menos un dato o el PIN. 201 `{id, estado: "pendiente"}`. 200 `{id, estado, idempotente: true}` si la clave ya existía. 503 si falta la tabla: la app conserva la carga y reintenta. Un 409 se muestra tal cual. |
| `POST` | `/vendedores-calle/prospectos` | Vendedor | Crea lead CRM con contacto, direccion y coordenadas; acepta `idempotency_key` y envia correo a admins del negocio. La app tambien manda `latitud`/`longitud` (juntas o ninguna), `fecha` (dia de negocio, hoy en ART) y `visitado_en` (ISO con zona): el potencial queda como visita del dia. Responde `lead_id`, `duplicado`, `email_enviado` y `visita_id`. Si la fecha del telefono no es hoy responde 409 y la app muestra el mensaje tal cual. |
| `POST` | `/vendedores-calle/objetivos` | Admin | Guarda `vendedor_id`, `desde`, `hasta`, `importe_objetivo`; no acepta periodos superpuestos. |
| `GET` | `/vendedores-calle/tablero?desde=YYYY-MM-DD&hasta=YYYY-MM-DD&vendedor_id=...` | Vendedor/Admin | Proyectados, visitados, clientes con venta, importe proyectado/vendido y porcentajes de cobertura, conversion, objetivo y venta contra proyectado. Admin omite `vendedor_id` para vista 360. |
| `GET` | `/vendedores-calle/rastro?fecha=YYYY-MM-DD&vendedor_id=...` | Admin | Puntos GPS y eventos de visita del periodo diario. Sin vendedor devuelve todos. |
| `POST` | `/mobile/tracking` | Vendedor | Ruta existente adaptada para lotes GPS y reintentos con `device_id`/`sequence`; cada punto debe corresponder al intervalo de una jornada. |

## Ejemplo de carga GPS

```json
{
  "device_id": "android-installation-id",
  "posiciones": [
    {"lat": -33.3012, "lng": -66.3371, "accuracy": 8.5, "speed": 2.1, "ts": 1794427200000, "sequence": 42}
  ]
}
```

## Ejemplo de prospecto

```json
{
  "nombre": "Comercio Ejemplo",
  "telefono": "+5492664000000",
  "email": "contacto@example.com",
  "cuit": "",
  "direccion": "Av. Ejemplo 123",
  "provincia": "San Luis",
  "localidad": "San Luis",
  "latitud": -33.3012,
  "longitud": -66.3371,
  "notas": "Prefiere contacto por la manana"
}
```

Una alta nueva responde `201` con `lead_id` y `email_enviado`. Un duplicado por telefono o email responde `200` con `duplicado: true`. Si no hay email de administrador o falla SMTP, el lead queda guardado y `email_enviado` es `false`.

## Verificación de cliente

`POST /vendedores-calle/clientes/{cliente_id}/verificacion`:

```json
{
  "latitud": -33.3012,
  "longitud": -66.3371,
  "precision_m": 12.5,
  "telefono": "2664000000",
  "email": "contacto@example.com",
  "direccion": "Av. Ejemplo 123",
  "dni": "20123456783",
  "ciudad": "San Luis",
  "codigo_postal": "5700",
  "observaciones": "Local en la esquina",
  "visita_id": 15,
  "idempotency_key": "6f1c3c4e-2b1a-4f0e-9c1d-0a0b0c0d0e0f"
}
```

`visita_id` es opcional y, si la app registró una visita de ese cliente en el día, manda el `id` devuelto por `POST /visitas`. `idempotency_key` es un UUID de hasta 120 caracteres y es obligatorio. Un string vacío no cuenta como dato. La misma clave se reutiliza si no hubo red o si el ERP responde 503 porque todavía no existe la tabla `clientes_verificaciones`. Una precisión peor que 50 m se advierte en la pantalla y no bloquea el envío. El alta queda en `pendiente` hasta que administración la apruebe; la app no edita la ficha directo. Si la clave ya existía, el POST responde 200 con el `estado` actual y `idempotente: true`, sin pisar la propuesta original.

Contrato de referencia: PR #561 de ElChesca/MultinegocioBaboons.

## Datos maestros y fuente de ventas

- La app Android se autentica contra `POST /login` con `{nombre, password}`. El token JWT contiene `negocio_id`, `vendedor_id` y `empleado_id` cuando corresponda.
- Clientes y zonas se administran desde Baboons. Los clientes proyectables se filtran por zona diaria y por el indicador `visita_<dia>` del cliente.
- El tablero suma ventas de Baboons no anuladas, no vinculadas a una nota de credito y no marcadas como nota de credito. La regla se basa en `ventas.estado`, `anulada_por_nc_id` y `es_nota_credito`.
- La primera version de asignacion de zona es por fecha. Si no hay registro diario, se toma `vendedores.zona_id` como zona base.

## Migracion de esquema

Migracion aplicada por el equipo en Neon: `migrations/vendedores_calle_mvp.sql`. Crea jornadas, mensajes, acuses, asignaciones, proyectados, visitas y objetivos; agrega campos de direccion/coordenadas al CRM y secuencia de dispositivo al GPS.
