# Auto Outfit

App Android que decide qué ropa ponerte cada día de la semana con la ropa de tu armario.

## Instalación

Descarga `AutoOutfit.apk` de la [última compilación](https://github.com/odoacro/auto-outfit/releases/tag/latest) e instálalo. Al abrirse, la app comprueba si hay una versión nueva y ofrece actualizarse.

## Uso

- **Semana.** Siete tarjetas desde hoy, con un dibujo de cada prenda pintado con su color. Marca en cada día si hace frío, templado, calor o lluvia y si es día de trabajo. Al cambiar el clima se conserva la ropa base y solo cambian las capas; si vuelves a un clima anterior, recupera su conjunto. «Otra combinación» cambia ese día y «Nueva semana» cambia todos.
- **Me lo he puesto.** Confirma el conjunto de hoy. Solo los días confirmados cuentan como usos; «Deshacer» lo anula.
- **Armario.** Tus prendas con sus usos limpios. Toca una para editarla. «He puesto la colada» vuelve a dejar toda la ropa limpia.
- **Ajustes.** Tema claro u oscuro, día de colada y semanas sin repetir un conjunto.

La interfaz usa la paleta Gruvbox y cumple WCAG 2.2 AA en contraste (texto ≥ 4,5:1, bordes de controles ≥ 3:1) y en tamaño de los objetivos táctiles (≥ 24 dp). En modo claro el acento es el azul apagado de Gruvbox, porque su verde agua no llega a 4,5:1.

El día de colada deja la ropa limpia al terminar.

## Reglas

1. Solo propone ropa con usos limpios hasta el día de colada. Los días de trabajo reservan su ropa antes que el resto.
2. Prefiere las prendas menos usadas, para que se use todo el armario.
3. No repite un conjunto (sin contar el calzado) de las últimas semanas, y evita la misma prenda dos días seguidos.
4. Frío: jersey y chaqueta. Templado: chaqueta. Calor: sin capas. Lluvia: jersey, impermeable y el calzado marcado para lluvia (las botas de trabajo), que no sale ningún otro día.
5. El jersey contrasta con lo que lleva debajo, y la chaqueta con lo que cubre. El contraste se mide en el espacio de color CIELAB.
6. La ropa formal (camisas Oxford, americana, pantalones de vestir, abrigo, boina) solo sale los días de trabajo.
7. El estilo de las prendas de un conjunto no se separa más de un nivel (deportivo, diario, arreglado, de vestir).
8. Los días de trabajo siguen una plantilla formal fija por día de la semana, con zapatos y cinturón negros. Con frío añaden el abrigo y la boina, y con lluvia el impermeable en lugar de la americana. Los tirantes, las deportivas viejas y el gorro de lana empiezan fuera de las combinaciones.
9. Si en una semana de frío no llegan los jerséis a la colada, repite uno y avisa.

## Datos

El estado se guarda en `estado.json`, dentro de la app. Se conserva al actualizar y se pierde al desinstalar.
