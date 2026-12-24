-- Actualiza una base de datos existente para la factura electronica (FEL).
-- La aplicacion lo ejecuta al habilitar FEL en Configuracion; solo crea lo que falte.
CREATE TABLE fel_documento (
    id INTEGER IDENTITY(1,1) PRIMARY KEY,
    venta_id INTEGER NOT NULL,
    ambiente NVARCHAR(20) NOT NULL,
    estado NVARCHAR(20) NOT NULL,
    tipo_dte NVARCHAR(10),
    numero_autorizacion NVARCHAR(64),
    serie NVARCHAR(40),
    numero NVARCHAR(100),
    numero_acceso NVARCHAR(100),
    fecha_emision DATETIME2,
    fecha_certificacion DATETIME2,
    id_receptor NVARCHAR(40),
    nombre_receptor NVARCHAR(MAX),
    direccion_receptor NVARCHAR(MAX),
    correo_receptor NVARCHAR(255),
    total FLOAT,
    xml NVARCHAR(MAX),
    xml_anulacion NVARCHAR(MAX),
    solicitud_json NVARCHAR(MAX),
    fecha_solicitud DATETIME2,
    intentos INTEGER,
    ultimo_error NVARCHAR(MAX),
    fecha_anulacion DATETIME2,
    motivo_anulacion NVARCHAR(MAX),
    usuario_anulo NVARCHAR(255),
    usuario_creo NVARCHAR(255),
    fecha_creacion DATETIME2,
    CONSTRAINT uq_fel_venta UNIQUE (venta_id, ambiente)
)
[GO]
CREATE UNIQUE INDEX uq_fel_autorizacion ON fel_documento (numero_autorizacion) WHERE numero_autorizacion IS NOT NULL
[GO]
ALTER TABLE productos ADD bien_servicio NVARCHAR(1)
[GO]
