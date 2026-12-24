-- Actualiza una base de datos existente para la factura electronica (FEL).
-- La aplicacion lo ejecuta al habilitar FEL en Configuracion; solo crea lo que falte.
CREATE TABLE fel_documento (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    venta_id INTEGER NOT NULL,
    ambiente TEXT NOT NULL,
    estado TEXT NOT NULL,
    tipo_dte TEXT,
    numero_autorizacion TEXT,
    serie TEXT,
    numero TEXT,
    numero_acceso TEXT,
    fecha_emision DATETIME,
    fecha_certificacion DATETIME,
    id_receptor TEXT,
    nombre_receptor TEXT,
    direccion_receptor TEXT,
    correo_receptor TEXT,
    total REAL,
    xml TEXT,
    xml_anulacion TEXT,
    solicitud_json TEXT,
    fecha_solicitud DATETIME,
    intentos INTEGER,
    ultimo_error TEXT,
    fecha_anulacion DATETIME,
    motivo_anulacion TEXT,
    usuario_anulo TEXT,
    usuario_creo TEXT,
    fecha_creacion DATETIME,
    CONSTRAINT uq_fel_venta UNIQUE (venta_id, ambiente)
)
[GO]
CREATE UNIQUE INDEX uq_fel_autorizacion ON fel_documento (numero_autorizacion)
[GO]
ALTER TABLE productos ADD COLUMN bien_servicio TEXT
[GO]
