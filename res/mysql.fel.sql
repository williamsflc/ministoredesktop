-- Actualiza una base de datos existente para la factura electronica (FEL).
-- La aplicacion lo ejecuta al habilitar FEL en Configuracion; solo crea lo que falte.
CREATE TABLE fel_documento (
    id INTEGER AUTO_INCREMENT PRIMARY KEY,
    venta_id INTEGER NOT NULL,
    ambiente VARCHAR(20) NOT NULL,
    estado VARCHAR(20) NOT NULL,
    tipo_dte VARCHAR(10),
    numero_autorizacion VARCHAR(64),
    serie VARCHAR(40),
    numero VARCHAR(100),
    numero_acceso VARCHAR(100),
    fecha_emision DATETIME,
    fecha_certificacion DATETIME,
    id_receptor VARCHAR(40),
    nombre_receptor TEXT,
    direccion_receptor TEXT,
    correo_receptor VARCHAR(255),
    total DOUBLE,
    xml LONGTEXT,
    xml_anulacion LONGTEXT,
    solicitud_json LONGTEXT,
    fecha_solicitud DATETIME,
    intentos INTEGER,
    ultimo_error TEXT,
    fecha_anulacion DATETIME,
    motivo_anulacion TEXT,
    usuario_anulo VARCHAR(255),
    usuario_creo VARCHAR(255),
    fecha_creacion DATETIME,
    CONSTRAINT uq_fel_venta UNIQUE (venta_id, ambiente)
)
[GO]
CREATE UNIQUE INDEX uq_fel_autorizacion ON fel_documento (numero_autorizacion)
[GO]
ALTER TABLE productos ADD COLUMN bien_servicio VARCHAR(1)
[GO]
