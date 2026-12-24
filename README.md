# MiniStore Desktop

MiniStore Desktop es una aplicación de escritorio para la administración de tiendas pequeñas. Esta diseñada con un estilo simple y lijero, enfocado en las funciones básicas para la administración de tiendas pequeñas. Con este enfoque el sistema tiene la capacidad de ejecutarse en equipos con poca RAM y CPU.

La aplicación incluye:

- Registro y administración de ventas.
- Control de productos e inventario, incluido el historial de cambios.
- Administración de categorías, proveedores y clientes.
- Gestión de usuarios con perfiles de administrador y vendedor.
- Reportes con exportación a CSV.
- Configuración del negocio, facturas, moneda y métodos de pago.
- Soporte para SQLite, PostgreSQL, MySQL, SQL Server y Oracle.

Descargar e instalar binarios:

  1. Confirmar que el equipo tiene instalado Java 17 o superior
  2. Descargar el archivo comprimido: [MinistoreDesktop-1-0.zip](packaged/MinistoreDesktop-1-0.zip)
  3. Descomprimir en una carpeta con permiso de escritura y ejecutar `MiniStoreDesktop.bat` en Windows o `./MiniStoreDesktop.sh` en Linux

Capturas:
--
![Captura 1](docs/captures/Ministore1.png)
![Captura 2](docs/captures/Ministore2.png)


## Prerrequisitos

- **JDK 17 o superior**. El proyecto se compila para Java 17.
- **Apache Maven 3.8 o superior**.
- Un entorno de escritorio con interfaz gráfica.
- Opcionalmente, **Apache NetBeans** para abrir y ejecutar el proyecto desde el IDE.
- 1 CPU, 1GB RAM, 1GB de Disco
- El sistema ha sido probado exitosamente en equipos ARM utilizando un Raspberry PI 3 (1GB RAM)

Compruebe la instalación de Java y Maven:

```bash
java -version
mvn -version
```

Para usar SQLite no es necesario instalar un servidor de base de datos. Para PostgreSQL, MySQL, SQL Server u Oracle se necesita:

- Un servidor accesible desde el equipo donde se ejecutará la aplicación.
- Una base de datos vacía.
- Un usuario con permisos para conectarse y crear tablas.

Los controladores JDBC de todos los motores soportados se descargan automáticamente como dependencias de Maven.



## Construcción

Desde la raíz del proyecto, ejecute:

```bash
mvn clean package
```

Maven generará:

- `target/MinistoreDesktop.jar`: archivo ejecutable de la aplicación.
- `target/lib/`: dependencias necesarias durante la ejecución.

Para compilar sin borrar previamente `target/`:

```bash
mvn package
```

### Zip para los usuarios

```bash
mvn clean package -Pzip
```

Genera `packaged/MinistoreDesktop-1-0.zip` con la aplicación, sus dependencias, `res/` y los iniciadores para Windows y Linux. Nunca incluye `res/db.properties` ni `data/`. El contenido se define en `src/main/dist/zip.xml` y el nombre, en la propiedad `zip.nombre` de `pom.xml`.

## Ejecución

Ejecute los comandos desde la raíz del proyecto. Esto es importante porque la aplicación carga desde `res/` los archivos de configuración, esquemas SQL y reportes.

### Mediante Java

Después de construir el proyecto:

```bash
java -jar target/MinistoreDesktop.jar
```

### Con los iniciadores

```bat
MiniStoreDesktop.bat
```

```bash
./MiniStoreDesktop.sh
```

Son los mismos que se incluyen en el zip. Usan el primer Java 17 o superior que encuentren en la carpeta `jre/`, en `JAVA_HOME` o en `PATH`, y explican el problema si no hay ninguno.

### Desde NetBeans

1. Seleccione **File > Open Project** y abra esta carpeta.
2. Verifique que el proyecto use un JDK 17 o superior.
3. Ejecute **Clean and Build Project**.
4. Ejecute **Run Project**.

La clase principal es:

```text
com.lasopro.ministore.desktop.MinistoreDesktop
```

## Configuración inicial

En la primera ejecución se abrirá un asistente con los siguientes pasos:

1. Seleccionar una base de datos local SQLite o configurar una conexión remota.
2. Probar la conexión y crear el esquema de tablas.
3. Definir el nombre de la aplicación, el logo y el encabezado de factura.
4. Crear el primer usuario con perfil de administrador.

Si se selecciona SQLite, la base de datos se crea en `data/<nombre>.db`. La configuración local de conexión se guarda en `res/db.properties`. Ambos elementos están excluidos del control de versiones.

Para iniciar nuevamente el asistente en un entorno de desarrollo, cierre la aplicación y elimine `res/db.properties`. Si también desea empezar con una base SQLite vacía, elimine el archivo correspondiente dentro de `data/`.

## Estructura principal

```text
.
├── pom.xml                 Configuración de Maven
├── MiniStoreDesktop.bat    Script de ejecución para Windows
├── MiniStoreDesktop.sh     Script de ejecución para Linux
├── packaged/               Zip para los usuarios
├── res/                    Configuración y scripts SQL por motor
├── data/                   Bases de datos SQLite locales
├── src/main/dist/          Contenido y descripción del zip
└── src/main/java/          Código fuente Java
```

## Motores de base de datos

El asistente incluye ejemplos de URL JDBC para los motores remotos:

```text
PostgreSQL: jdbc:postgresql://localhost:5432/ministore
MySQL:      jdbc:mysql://localhost:3306/ministore?useSSL=false&serverTimezone=UTC
SQL Server: jdbc:sqlserver://localhost:1433;databaseName=ministore;encrypt=true;trustServerCertificate=true
Oracle:     jdbc:oracle:thin:@localhost:1521/FREEPDB1
```

Los esquemas y consultas específicas de cada motor se encuentran en `res/`.

## Archivos locales

- `res/db.properties`: conexión seleccionada durante la configuración inicial.
- `data/`: archivos de bases de datos SQLite.
- `app.log`: registro de eventos y errores.

Estos archivos pueden contener información local o sensible y no deben agregarse al repositorio.
