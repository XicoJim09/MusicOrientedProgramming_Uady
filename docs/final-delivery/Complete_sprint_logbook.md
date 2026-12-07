# Bitácora General de Sprints y Seguimiento — AUDY

Este documento recopila el seguimiento completo del proyecto **AUDY** a lo largo de la **Primera entrega** (planeación, conceptualización y logística del equipo), **Segunda Entrega** (diseño, requisitos y arquitectura) y la **Tercera Entrega Final** (implementación del núcleo, interfaz de escritorio, pruebas, versión web en Spring Boot y despliegue en Render).

---

# Parte 1: Primera Entrega — Conceptualización y Diseño Preliminar

**Duración del Sprint:** 3 Semanas (14 de septiembre al 03 de octubre)  
**Equipo de Trabajo (5 integrantes activos en esta entrega):**
1. Antochiw Flores Andrés
2. Couoh Mis Guillermo Moises
3. Gil Juárez Joshua Nabil
4. Jiménez Hernández Xicoténcatl
5. Thibault Raphael Didier Alexandre  
*(Nota: Medina Uitz Eleazar no participó en esta primera entrega).*

## Semana 1: Ideación, Alcance y Objetivo Principal
**Fechas:** 14 de septiembre al 19 de septiembre  
**Objetivo de la semana:** Definir el concepto central de AUDY, su diferenciador frente a recomendadores convencionales y redactar el planteamiento inicial.

| Actividad | Responsable(s) | Estado | Resultados / Enlaces |
| :--- | :--- | :--- | :--- |
| Lluvia de ideas y definición del problema de descubrimiento musical. | Todos | Completado | Notas de arranque |
| Redactar la Introducción del proyecto (*Introduction*). | Joshua | Completado | [Carpeta `docs/`](../) |
| Definir el Objetivo Principal (*Primary Objective*). | Joshua | Completado | [Carpeta `docs/`](../) |
| Investigar APIs musicales viables (Spotify Web API y Last.fm API). | Alexandre, Guillermo | Completado | Comparativa preliminar |

* **Reuniones y Acuerdos:**
  * Reunión de arranque (lunes): Se definió que AUDY partirá de una canción conocida por el usuario para explorar géneros, subgéneros y artistas relacionados, evitando recomendaciones puramente *mainstream* o repetitivas.
  * Se acordó considerar inicialmente la **Spotify Web API** como fuente principal de metadatos.
* **Problemas Encontrados:** Delimitar el alcance inicial del proyecto para que fuera viable en el semestre sin depender de bases de datos estáticas.

## Semana 2: Requisitos Funcionales y Flujo del Sistema
**Fechas:** 21 de septiembre al 26 de septiembre  
**Objetivo de la semana:** Establecer los primeros requisitos funcionales del sistema y diagramar el flujo lógico de recomendación.

| Actividad | Responsable(s) | Estado | Resultados / Enlaces |
| :--- | :--- | :--- | :--- |
| Redactar los Requisitos Funcionales preliminares (`RF-01` a `RF-08`). | Guillermo | Completado | [Carpeta `docs/`](../) |
| Diseñar el diagrama de flujo preliminar del sistema (*Preliminary System Flow*). | Xicoténcatl | Completado | [Carpeta `docs/`](../) |
| Validar coherencia entre los pasos del flujo y los RF-01 a RF-08. | Guillermo, Joshua | Completado | Revisión cruzada |

* **Reuniones y Acuerdos:**
  * Sincronización de diseño (jueves): Se validó el flujo completo desde el ingreso de la canción en el buscador, la consulta a la API de Spotify, la extracción en paralelo de artista y géneros/subgéneros, hasta el filtro inteligente y la entrega de recomendaciones.
* **Problemas Encontrados:** Dudas sobre cómo equilibrar la afinidad (géneros principales) con la exploración (subgéneros) en el filtro preliminar.

## Semana 3: Abstracción Preliminar de Clases y Video-Presentación
**Fechas:** 28 de septiembre al 03 de octubre  
**Objetivo de la semana:** Proponer el modelo inicial de clases orientadas a objetos y producir el video de presentación de la primera secuencia.

| Actividad | Responsable(s) | Estado | Resultados / Enlaces |
| :--- | :--- | :--- | :--- |
| Definir abstracción preliminar de clases (`Track`, `Artist`, `SpotifyAPIClient`, `DiscoveryEngine`). | Alexandre | Completado | [Carpeta `docs/`](../) |
| Grabar y editar la video-presentación (*AUDY Video-Presentation — First Sequence*). | Andrés | Completado | [Video en `docs/`](../) |
| Integración del documento de Primera Entrega y subida al repositorio. | Todos (5 activos) | Completado | [README principal (`main`)](../../../main/README.md) |

* **Reuniones y Acuerdos:**
  * Cierre de primera entrega (viernes): Se acordó separar la lógica de descubrimiento (`DiscoveryEngine`) de la comunicación con la API externa (`SpotifyAPIClient`) para facilitar cambios futuros de proveedor.
* **Problemas Encontrados:** El diseño aún no contemplaba requisitos no funcionales (RNF), manejo de excepciones ni interfaz gráfica detallada; se agendó su refinamiento para la Segunda Entrega.

---

# Parte 2: Segunda Entrega — Diseño, Requisitos y Arquitectura

**Duración del Sprint:** 1 Mes (4 Semanas: 06 de octubre al 31 de octubre)  
**Equipo de Trabajo (6 integrantes):**
1. Antochiw Flores Andrés
2. Couoh Mis Guillermo Moises
3. Gil Juárez Joshua Nabil
4. Jiménez Hernández Xicoténcatl
5. Medina Uitz Eleazar
6. Thibault Raphael Didier Alexandre

## Semana 1: Refinamiento de Requisitos y Diseño de Flujo
**Fechas:** 06 de octubre al 10 de octubre  
**Objetivo de la semana:** Actualizar los requerimientos funcionales y no funcionales y comenzar el diseño de interfaces y casos de uso.

| Actividad | Responsable(s) | Estado | Resultados / Enlaces |
| :--- | :--- | :--- | :--- |
| Refinar RF y agregar RNF. | Guillermo | Completado | [Documentación (`docs/`)](../) |
| Diseñar flujo en Figma (búsqueda predictiva, errores). | Joshua | Completado | Enlace a Figma |
| Redactar historias de usuario basadas en RF-01 al RF-11. | Eleazar | Completado | [Casos de uso e historias](../casos-de-uso/README.md) |
| Crear el formato de bitácora. | Xicoténcatl | Completado | [Bitácora de Sprint](./Complete_sprint_logbook.md) |

* **Reuniones y Acuerdos:**
  * Reunión de inicio (martes): Se acordó fusionar antiguos RF-4/RF-5 en el nuevo RF-06.
  * Se decidió usar SpotifyAPI y MusicBrainzAPI.
* **Problemas Encontrados:** Dudas sobre cómo medir el tiempo de respuesta del predictivo (RNF-04). Se resolvió investigando sobre `lastKeystrokeTimestamp`.

## Semana 2: Arquitectura y Modelado UML
**Fechas:** 12 de octubre al 17 de octubre  
**Objetivo de la semana:** Consolidar la arquitectura MVC parcial y refinar el diagrama de clases.

| Actividad | Responsable(s) | Estado | Resultados / Enlaces |
| :--- | :--- | :--- | :--- |
| Definir clientes de API y manejo de excepciones. | Alexandre, Andrés | Completado | [Código fuente (`com/audy`)](../../src/main/java/com/audy) |
| Crear diagrama de clases UML (Mermaid). | Alexandre | Completado | [Documentación (`docs/`)](../) |
| Finalizar mockups de la vista de resultados. | Joshua | Completado | Enlace a Figma |
| Organizar rama de segunda entrega y el índice MD. | Xicoténcatl | Completado | [Índice de documentación](../../README.md) |

* **Reuniones y Acuerdos:**
  * Reunión de sincronización (jueves): Se acordó la estructura de `APIClientException` para manejar errores (RF-11).
* **Problemas Encontrados:** El UML original no contemplaba el patrón MVC para la interfaz (faltan Controladores y Vistas). Quedó asignado para revisión en Semana 3.

## Semana 3: Vinculación y Organización de Repositorio
**Fechas:** 20 de octubre al 24 de octubre  
**Objetivo de la semana:** Mapear requisitos contra el diseño y preparar las evidencias para la entrega.

| Actividad | Responsable(s) | Estado | Resultados / Enlaces |
| :--- | :--- | :--- | :--- |
| Crear tabla de trazabilidad RF/RNF vs Clases. | Xicoténcatl | Completado | [Documentación (`docs/`)](../) |
| Corregir el UML agregando clases de Vista y Controlador. | Alexandre, Andrés | Completado | [Documentación (`docs/`)](../) |
| Compilar evidencias y verificar enlaces del repositorio. | Joshua, Guillermo | Completado | [README.md](../../README.md) |

* **Reuniones y Acuerdos:**
  * Revisión cruzada (viernes): Se detectó que los requisitos de UI (RF-01, RF-08, RF-10) no tenían clases en el UML, por lo que se devolvió para corrección.
* **Problemas Encontrados:** Conflictos de fusión en GitHub al integrar los documentos de requisitos y la bitácora. Se resolvieron en llamada.

## Semana 4: Presentación y Cierre de Segunda Entrega
**Fechas:** 26 de octubre al 31 de octubre  
**Objetivo de la semana:** Medir la contribución y preparar el guion y ensayo de la presentación de 5 minutos.

| Actividad | Responsable(s) | Estado | Resultados / Enlaces |
| :--- | :--- | :--- | :--- |
| Acordar método de métrica y asignar porcentajes. | Todos | Completado | Matriz de evaluación |
| Redactar guion de la presentación resumiendo cambios. | Andrés, Eleazar | Completado | Guion / Diapositivas |
| Ensayo general cronometrado. | Andrés, Eleazar | Completado | N/A |
| Revisión final del índice Markdown y entrega. | Guillermo, Joshua, Xicoténcatl | Completado | [README.md (`main`)](../../../main/README.md) |

* **Reuniones y Acuerdos:**
  * Planificación de cierre (viernes): Se dividieron los temas de la presentación (Requisitos, Arquitectura, Limitaciones).
* **Problemas Encontrados:** Ajustar el tiempo de la presentación a exactamente 5 minutos requirió varios ensayos.

---

# Parte 3: Tercera Entrega (Final) — Implementación, Pruebas y Despliegue Web

**Duración del Sprint:** 5 Semanas (02 de noviembre al 07 de diciembre)  
**Equipo de Trabajo (4 integrantes activos):**
1. Couoh Mis Guillermo Moises *(Developer & QA)*
2. Gil Juárez Joshua Nabil *(Product Owner)*
3. Jiménez Hernández Xicoténcatl *(Scrum Master)*
4. Thibault Raphael Didier Alexandre *(Software Architect & Lead Developer)*

## Semana 1: Reorganización del Equipo e Implementación del Núcleo
**Fechas:** 02 de noviembre al 07 de noviembre  
**Objetivo de la semana:** Redistribuir la carga de trabajo entre los 4 integrantes activos y programar el motor de recomendaciones (`DiscoveryEngine`) sin dependencias externas.

| Actividad | Responsable(s) | Estado | Resultados / Enlaces |
| :--- | :--- | :--- | :--- |
| Reasignar tareas y actualizar el tablero de seguimiento. | Xicoténcatl, Joshua | Completado | [Bitácora de Sprint](./Complete_sprint_logbook.md) |
| Implementar `JsonParser` recursivo sin librerías externas. | Alexandre | Completado | [`src/main/java/com/audy`](../../src/main/java/com/audy) |
| Integrar clientes de API (Deezer, Spotify, MusicBrainz) y manejo de excepciones (RF-11). | Alexandre, Guillermo | Completado | [`src/main/java/com/audy`](../../src/main/java/com/audy) |
| Verificar cobertura de requisitos RF-01 a RF-11 en el código base. | Joshua | Completado | [Documentación final](../../README.md) |

* **Reuniones y Acuerdos:**
  * Reunión de reorganización (lunes): Se redistribuyeron las responsabilidades entre los 4 integrantes activos.
  * Se acordó priorizar la API de Deezer como fuente principal de grafo colaborativo para operar sin requerir llaves de API (*Zero-Config*).
* **Problemas Encontrados:** Restricciones de autenticación en endpoints de Spotify. Se resolvió manteniendo la arquitectura modular multi-API (RNF-05) con Deezer como proveedor principal activo.

## Semana 2: Interfaz de Escritorio (Java Swing) y Búsqueda Predictiva
**Fechas:** 09 de noviembre al 14 de noviembre  
**Objetivo de la semana:** Desarrollar la interfaz gráfica de escritorio fiel a los mockups de Figma e implementar el autocompletado en tiempo real.

| Actividad | Responsable(s) | Estado | Resultados / Enlaces |
| :--- | :--- | :--- | :--- |
| Construir la interfaz principal en Java Swing (`Main.java`). | Alexandre | Completado | [`Main.java`](../../src/main/java/com/audy/Main.java) |
| Implementar ventana flotante de autocompletado con *debounce* (RF-02, RNF-04). | Alexandre, Guillermo | Completado | [`src/main/java/com/audy`](../../src/main/java/com/audy) |
| Diseñar e integrar assets visuales, enlaces externos y vista previa de audio (30s). | Joshua, Xicoténcatl | Completado | [`src/main/java/com/audy`](../../src/main/java/com/audy) |
| Validar flujo de usuario y manejo de errores en pantalla. | Joshua | Completado | Reporte de revisión de UI |

* **Reuniones y Acuerdos:**
  * Revisión de interfaz (jueves): Se validó que la ventana flotante de sugerencias no robe el foco del teclado durante la escritura.
* **Problemas Encontrados:** Conflictos de foco del mouse al abrir el menú desplegable en Swing. Se solucionó implementando una ventana flotante *non-focus-stealing* con temporizador de *debounce*.

## Semana 3: Filtrado Adaptativo y Pruebas Automatizadas (F8)
**Fechas:** 16 de noviembre al 21 de noviembre  
**Objetivo de la semana:** Implementar el filtrado adaptativo de popularidad (RF-07) y construir la suite de verificación automatizada.

| Actividad | Responsable(s) | Estado | Resultados / Enlaces |
| :--- | :--- | :--- | :--- |
| Implementar mapeo y filtrado adaptativo de popularidad (0–100) (RF-07). | Alexandre | Completado | [`src/main/java/com/audy`](../../src/main/java/com/audy) |
| Desarrollar suite de 37 pruebas automatizadas (parsing JSON, deduplicación, debounce, recuperación de errores). | Guillermo, Alexandre | Completado | [Documentación de pruebas (`README.md`)](../../README.md) |
| Actualizar documentación de casos de uso (`F7-use-cases.md`). | Xicoténcatl, Joshua | Completado | [`F7-use-cases.md`](./F7-use-cases.md) |
| Ejecutar pruebas de regresión y documentar resultados. | Guillermo | Completado | [Documentación final](../../README.md) |

* **Reuniones y Acuerdos:**
  * Sesión de QA (viernes): Se revisaron los 37 casos de prueba automatizados y se dio luz verde a la estabilidad del motor `DiscoveryEngine`.
* **Problemas Encontrados:** Duplicados ocasionales en recomendaciones al consultar artistas relacionados. Se corrigió reforzando la lógica de deduplicación y agregando pruebas específicas.

## Semana 4: Arquitectura Dual (Spring Boot Web) y Contenerización
**Fechas:** 23 de noviembre al 29 de noviembre  
**Objetivo de la semana:** Exponer el mismo núcleo `DiscoveryEngine` en una aplicación web con Spring Boot y empaquetarla con Docker.

| Actividad | Responsable(s) | Estado | Resultados / Enlaces |
| :--- | :--- | :--- | :--- |
| Configurar proyecto Maven (`pom.xml`) y capa REST en Spring Boot (`AudyWebApplication.java`). | Xicoténcatl, Alexandre | Completado | [`pom.xml`](../../../web-springboot/pom.xml) / [Rama `web-springboot`](../../../../tree/web-springboot) |
| Implementar endpoints REST (`/api/health`, `/api/predict`, `/api/search`, `/api/recommendations`). | Alexandre, Xicoténcatl | Completado | [Código Web (`web-springboot`)](../../../web-springboot/src/main/java/com/audy) |
| Adaptar la interfaz visual a web (HTML5 Canvas / `index.html`) usando los assets de escritorio. | Xicoténcatl, Joshua | Completado | [`index.html`](../../../web-springboot/src/main/resources/static/index.html) |
| Crear `Dockerfile` y probar ejecución en contenedor local. | Xicoténcatl | Completado | [`Dockerfile`](../../../web-springboot/Dockerfile) |

* **Reuniones y Acuerdos:**
  * Sincronización técnica (miércoles): Se acordó mantener el núcleo `DiscoveryEngine` intacto y libre de dependencias, encapsulándolo dentro del servicio de Spring Boot para no afectar la versión de escritorio.
* **Problemas Encontrados:** Ajustes en las rutas de recursos estáticos y configuración del puerto dinámico para el entorno de producción.

## Semana 5: Despliegue en Render, Documentación Final y Cierre
**Fechas:** 30 de noviembre al 06 de diciembre  
**Objetivo de la semana:** Desplegar la aplicación web en la nube, consolidar las ramas de GitHub y finalizar la documentación de entrega.

| Actividad | Responsable(s) | Estado | Resultados / Enlaces |
| :--- | :--- | :--- | :--- |
| Configurar despliegue en Render mediante Docker y variable `PORT`. | Xicoténcatl | Completado | [AUDY Web en vivo](https://audy-web.onrender.com) |
| Consolidar documentación final en la rama `tercera-entrega-final`. | Xicoténcatl, Guillermo, Joshua | Completado | [README (`tercera-entrega-final`)](../../README.md) |
| Actualizar `README.md` en `main` y `web-springboot` (arquitectura dual, endpoints, insignias y equipo). | Xicoténcatl, Guillermo | Completado | [`main`](../../../main/README.md) y [`web-springboot`](../../../web-springboot/README.md) |
| Verificación final de enlaces, demo en vivo y preparación de cierre. | Todos | Completado | [Repositorio GitHub (`main`)](../../../main/README.md) |

* **Reuniones y Acuerdos:**
  * Cierre de proyecto (sábado): Se validó el funcionamiento de la demo en vivo en Render, la compilación local de escritorio y la consistencia de todos los documentos en GitHub.
* **Problemas Encontrados:** Sincronización de cambios entre las ramas `main`, `tercera-entrega-final` y `web-springboot`. Se resolvió organizando los commits por rama y verificando el estado limpio antes de hacer `push`.