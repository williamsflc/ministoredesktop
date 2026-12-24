#REPORTE: Productos proximos a agotarse o agotados
select codigo, codigo_proveedor, nombre, precio_compra, stock, min_stock
from productos
where stock <= min_stock
  and activo = 'Activo'
order by 3


#REPORTE: Productos próximos a vencer
select codigo, nombre, marca, fecha_vencimiento, stock, precio_compra
from productos
where fecha_vencimiento is not null
  and fecha_vencimiento between cast(getdate() as date) and dateadd(month, 6, cast(getdate() as date))
  and activo = 'Activo'
order by fecha_vencimiento, nombre
