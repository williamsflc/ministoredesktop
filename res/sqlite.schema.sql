-- APP definition
CREATE TABLE APP(
    nombre TEXT,
    fecha_creacion DATETIME
)
[GO]


-- categorias definition
CREATE TABLE categorias (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    nombre TEXT UNIQUE NOT NULL,
    fecha_creacion DATETIME,
    fecha_modificacion DATETIME,
    usuario_creo TEXT,
    usuario_modifico TEXT
)
[GO]


-- clientes definition
CREATE TABLE clientes(
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    documento TEXT NOT NULL,
    nombre TEXT NOT NULL,
    email TEXT,
    telefono TEXT,
    direccion TEXT,
    fecha_creacion DATETIME,
    fecha_modificacion DATETIME,
    usuario_creo TEXT,
    usuario_modifico TEXT
)
[GO]


-- config definition
CREATE TABLE config(
    nombre TEXT PRIMARY KEY,
    valor TEXT
)
[GO]


-- desc_x_total_venta definition
CREATE TABLE desc_x_total_venta(
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    venta_id INTEGER,
    tipo TEXT,
    monto REAL,
    detalle TEXT
)
[GO]


-- historico_inventario definition
CREATE TABLE historico_inventario (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    fecha DATETIME NOT NULL,
    proveedor_id INTEGER,
    numero_pedido TEXT,
    fecha_pedido DATE,
    accion TEXT,
    "user" TEXT,
    stock_actual REAL,
    nuevo_stock REAL,
    producto_id INTEGER
)
[GO]


-- productos definition
CREATE TABLE productos (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    codigo TEXT UNIQUE NOT NULL,
    codigo_proveedor TEXT,
    nombre TEXT NOT NULL,
    descripcion TEXT,
    marca TEXT,
    precio_compra REAL NOT NULL,
    precio_venta REAL NOT NULL,
    stock REAL NOT NULL DEFAULT 0,
    proveedor_id INTEGER,
    categoria_id INTEGER,
    fecha_creacion DATETIME,
    fecha_modificacion DATETIME,
    usuario_creo TEXT,
    usuario_modifico TEXT,
    activo TEXT,
    min_stock REAL DEFAULT 0,
    fecha_vencimiento DATE,
    bien_servicio TEXT
)
[GO]


-- proveedores definition
CREATE TABLE proveedores (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    nombre TEXT NOT NULL,
    telefono TEXT,
    direccion TEXT,
    email TEXT,
    fecha_creacion DATETIME,
    fecha_modificacion DATETIME,
    usuario_creo TEXT,
    usuario_modifico TEXT
)
[GO]


-- tmp definition
CREATE TABLE tmp(
    producto_id INTEGER,
    cantidad_vendida REAL
)
[GO]


-- usuario definition
CREATE TABLE usuario(
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    "user" TEXT UNIQUE NOT NULL,
    pass TEXT NOT NULL,
    nombre TEXT NOT NULL,
    tipo TEXT NOT NULL
)
[GO]


-- venta_detalle definition
CREATE TABLE venta_detalle (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    venta_id INTEGER NOT NULL,
    producto_id INTEGER NOT NULL,
    nombre_producto TEXT NOT NULL,
    precio REAL NOT NULL,
    cantidad REAL NOT NULL,
    total REAL NOT NULL,
    descuento REAL
)
[GO]


-- fel_documento definition: facturas electronicas (FEL). El XML es el documento legal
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


-- ventas definition
CREATE TABLE ventas (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    hash TEXT NOT NULL,
    fecha DATETIME NOT NULL,
    total REAL NOT NULL,
    descuento REAL NOT NULL,
    descuento_detalle TEXT,
    total_a_pagar REAL NOT NULL,
    efectivo REAL NOT NULL,
    tarjeta REAL NOT NULL,
    cambio REAL NOT NULL,
    cliente_id INTEGER NOT NULL,
    factura_nit TEXT,
    factura_nombre TEXT,
    factura_email TEXT,
    factura_telefono TEXT,
    factura_direccion TEXT,
    enviar_factura TEXT,
    estado TEXT,
    fecha_creacion DATETIME,
    fecha_modificacion DATETIME,
    usuario_creo TEXT,
    usuario_modifico TEXT
)
[GO]


INSERT INTO APP(nombre, fecha_creacion)
VALUES ('MINISTORE', unixepoch('now') * 1000)
[GO]


INSERT INTO config(nombre, valor) VALUES
('desc.x.venta.y.prod',     'Habilitado'),
('desc.x.venta.total',      'Habilitado'),
('desc.x.cliente',          'Habilitado'),
('desc.x.producto',         'Habilitado'),
('app.name',                'MiniStore'),
('app.logo',                'res/logo.png'),
('app.currency',            'Q'),
('app.product.page.size',   '40'),
('app.log.file',            'app.log'),
('app.payment.method',      'CASH'),
('app.product.code.prefix', 'M'),
('app.product.code.starts', '7001'),
('app.ui.font.size',        '13'),
('app.print.font.size',     '10'),
('app.ruta.imagen.producto', ''),
('app.invoice.header',      'MINI STORE
<ubicacion>
* Comprobante *
Cliente: ${nit_cliente} - ${nombre_cliente}
Asesor: ${asesor}
Fecha y hora:  ${fecha_y_hora}
'),
('app.invoice.footer',      ' ¡Ha sido un placer atenderle! ')
[GO]
