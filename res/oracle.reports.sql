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
  and fecha_vencimiento between trunc(current_date) and add_months(trunc(current_date), 6)
  and activo = 'Activo'
order by fecha_vencimiento, nombre
