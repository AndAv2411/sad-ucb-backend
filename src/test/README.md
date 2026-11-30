# Pruebas del backend

Separadas por tipo en dos carpetas de fuentes de prueba, que el `pom.xml` declara con `build-helper-maven-plugin`. Los
paquetes son los mismos que en `src/main/java`, así que cada prueba ve lo package-private de la clase que prueba.

| Carpeta | Tipo | Qué prueba |
|---|---|---|
| `unitarias/java/` | Unitarias | 26 clases. Las reglas de negocio aisladas, sin Spring ni base de datos, con dobles de Mockito: la máquina de estados de las sub-fases y sus tres firmas (`FaseServiceTest`), lo que bloquea cada firma en la 3.1 y la 3.2, el cálculo de materialidad contra los casos BEBA y MACOFI de la cátedra, la revisión de hallazgos, la matriz de permisos por rol, el sorteo con semilla, la lectura de poblaciones en Excel, el enmascarado de datos para la IA, entre otras. |
| `integracion/java/` | Integración | 47 clases. La aplicación completa (Spring Boot) contra un PostgreSQL 18 con pgvector real, levantado por Testcontainers: cada endpoint con sus permisos, validaciones, bloqueo optimista, migraciones de Flyway y efectos en la base. Incluye los dobles de servicios externos (`ServicioIaFalso`, `GoogleFalso`) y `TestcontainersConfiguration`. |

```
mvn test                      # todas (necesita Docker para las de integración)
mvn test -Dtest='*ServiceTest,FirmasDel*Test,FlujogramasDeLaFaseTest,RolProyectoTest'   # algunas unitarias, en segundos
```

La **regresión automática** es la CI (`.github/workflows/ci.yaml`): en cada push corre todas las pruebas, construye la
imagen de Docker y comprueba que el contenedor arranca sano.
