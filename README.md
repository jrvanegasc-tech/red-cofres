<p align="center"><img src="docs/img/banner.png" alt="Red de Cofres"></p>


**Mod para Minecraft Java 1.21.1 (Fabric)** · [English below](#english)

¿Tienes cofres por toda la base y nunca encuentras nada? Con Red de Cofres pones un **PC de registro** en tu base, vinculas tu **celular** y buscas cualquier ítem: te dice en qué cofre está, te lo marca a través de las paredes y te ilumina la casilla cuando abres el cofre.

![PC de registro](docs/img/kiosco.jpg)

## Capturas

| Buscar en el celular | Listas de materiales | Agregar material |
|:---:|:---:|:---:|
| ![Buscador](docs/img/celular-buscar.jpg) | ![Lista](docs/img/lista.jpg) | ![Agregar](docs/img/agregar-material.jpg) |

**El cofre se ve a través de las paredes…**

![Cofre marcado](docs/img/cofre-marcado.jpg)

**…y al abrirlo brilla la casilla del ítem.**

![Cofre abierto](docs/img/cofre-abierto.jpg)

**Buscador junto al inventario (E)**

![Panel del inventario](docs/img/panel-inventario.jpg)

## Características

- **PC de registro (kiosco de 2 bloques):** registra todos los contenedores a su alrededor sin que tengas que abrirlos. Funciona con cofres, cofres dobles, barriles, shulkers, tolvas, hornos y demás.
- **Celular:** buscador con forma de teléfono que muestra el ítem, la cantidad, el cofre donde está, la distancia y una flecha que apunta hacia él.
- **Marcado a través de las paredes:** el cofre se ilumina hasta que sacas el ítem, y al abrirlo brilla la casilla donde está.
- **Busca dentro de shulkers y bolsas.**
- **Panel en el inventario:** si llevas el celular encima, al abrir el inventario (E) aparece un buscador a la derecha.
- **Memoria:** si estás lejos de la base, el celular muestra lo último que registró cada PC.
- **Mejoras con chips:**
  - PC: nivel 1 a 4 (cubre 16, 32, 64 o 100 bloques).
  - Celular: nivel 1 a 3 (se conecta a 1, 3 o 5 PCs).
- **Listas de materiales:** crea listas para tus granjas. El mod cuenta lo que tienes, y lo completo se tacha y baja al final. Cada lista elige qué contar: **todo**, **solo el inventario** o **solo los cofres**.

## Recetas

| PC de registro | Celular | Chip de mejora |
|:---:|:---:|:---:|
| ![Receta del PC](docs/img/receta-pc.jpg) | ![Receta del celular](docs/img/receta-celular.jpg) | ![Receta del chip](docs/img/receta-chip.jpg) |
| 5 hierro, 1 redstone, 2 paneles de vidrio, 1 cofre | 6 hierro, 1 panel de vidrio, 1 redstone, 1 perla de ender | 4 oro, 4 redstone, 1 diamante |

## Cómo se usa

1. Pon el PC de registro en tu base. Necesita un bloque libre encima.
2. Dale clic derecho al PC con el celular para vincularlo.
3. Dale clic derecho al aire con el celular para buscar.
4. Para mejorar el PC, dale clic derecho con un chip. Para mejorar el celular, tenlo en una mano, el chip en la otra, y dale clic derecho.
5. Dale clic derecho al PC con la mano vacía para abrir las listas de materiales.

## Instalación

1. Instala [Fabric Loader](https://fabricmc.net/use/) para Minecraft **1.21.1**.
2. Descarga [Fabric API](https://modrinth.com/mod/fabric-api) para 1.21.1.
3. Descarga `red-cofres-x.x.x.jar` desde [Releases](https://github.com/jrvanegasc-tech/red-cofres/releases).
4. Pon los dos archivos en `.minecraft/mods`.

El mod está pensado para jugar en un solo jugador. En un servidor, tiene que estar instalado tanto en el servidor como en cada jugador.

## Compilar desde el código

Necesitas Java 21.

```
gradlew build
```

El archivo queda en `build/libs/`.

## Aportes

Las ideas, reportes de errores y mejoras son bienvenidos. Lee [CONTRIBUTING.md](CONTRIBUTING.md) antes de enviar código: todo aporte que se incluya recibe crédito.

## Licencia

© 2026 Jairo Vanegas. Todos los derechos reservados. Puedes descargar y usar el mod para jugar, pero no redistribuirlo ni publicar versiones modificadas sin permiso. Consulta [LICENSE](LICENSE).

---

<a name="english"></a>
# Red de Cofres (English)

**Minecraft Java 1.21.1 mod (Fabric)**

Place a **Registry PC** in your base, link your **phone**, and search for any item. The mod tells you which chest it is in, highlights that chest through walls, and lights up the slot when you open it.

**Features:** a 2-block kiosk PC that indexes nearby containers without opening them (double chests, barrels, shulkers, etc.); a phone app with distance and a direction arrow; highlighting through walls; search inside shulker boxes and bundles; a search panel next to your inventory; remembered data for PCs that are far away; upgrade chips (PC range 16/32/64/100, phone links 1/3/5 PCs); and material lists for your farms that count what you have and strike out completed items.

**Install:** Fabric Loader + Fabric API for 1.21.1, then put the jar from [Releases](https://github.com/jrvanegasc-tech/red-cofres/releases) into `.minecraft/mods`.

**License:** © 2026 Jairo Vanegas. All rights reserved. Contributions are welcome and credited; see [CONTRIBUTING.md](CONTRIBUTING.md).
