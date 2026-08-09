# Canchon Hardcore

Mod de servidor para Minecraft Java 26.2 con Fabric Loader 0.19.3. Fue preparado para el servidor CanchonHardSex de Exaroton.

Los jugadores no necesitan instalar este mod. El servidor necesita Fabric API `0.156.0+26.2` o una version compatible para Minecraft 26.2.

## Instalacion en Exaroton

1. Detene el servidor.
2. En `Respaldos`, crea un respaldo manual del mundo.
3. Entra en `Archivos` y abre la carpeta `mods`.
4. Sube `canchonhardcore-1.0.0.jar`.
5. Verifica que tambien este instalado Fabric API para Minecraft 26.2.
6. Inicia el servidor y revisa la consola.
7. Debe aparecer el mensaje `Canchon Hardcore listo`.

No subas el archivo que termina en `-sources.jar`.

Despues del primer inicio se crea:

```text
config/canchonhardcore.json
```

Los datos de vidas, corazones, tiempo diario y temporizador de PVP se guardan dentro del mundo en:

```text
canchonhardcore-data.json
```

## Reglas incluidas

- 3 vidas por jugador cada dia.
- La tercera muerte pasa al jugador a espectador hasta el siguiente dia.
- Cada muerte quita un corazon maximo permanente.
- Las vidas y corazones aparecen en TAB y en el scoreboard lateral.
- Limite de 3 horas conectado por dia.
- PVP apagado 55 minutos y encendido 5 minutos.
- El scoreboard lateral muestra cuanto falta para activar o desactivar el PVP.
- Pociones de Vida bebibles y arrojadizas: 75% exito, 20% fallo y 5% veneno.
- Los totems tienen 30% de fallar y se consumen al fallar.
- 90% de los zombies y esqueletos son normales; el 10% restante tiene tres niveles de dificultad.
- Las armas equipadas por zombies y esqueletos tienen 5% de probabilidad de caer.
- Los animales atacan durante 30 segundos al jugador que los golpeo.
- Cada 10 minutos hay una comprobacion de 1% por jugador para generar un creeper nuclear invulnerable con fusible de 3 segundos e instakill al objetivo.
- Las manzanas doradas tienen efectos reducidos y tiempo de espera.
- El melon reluciente necesita ocho bloques de oro.

## Pocion de Vida

La receta produce una Pocion de Vida y necesita:

- 8 bloques de oro
- 1 botella de agua en el centro

La pocion recupera un corazon maximo permanente, pero nunca aumenta al jugador por encima de 10 corazones.

## Comandos

Comandos para todos:

```text
/canchon estado
/canchon pvp
```

Comandos para operadores:

```text
/canchon pocion <jugador>
/canchon nuclear <jugador>
/canchon setvidas <jugador> <0-3>
/canchon recargar
```

`/canchon pocion` entrega tres pociones y sirve para probarlas. `/canchon nuclear` genera el creeper especial cerca del jugador indicado.

## Configuracion

Detene el servidor antes de editar `config/canchonhardcore.json`. Tambien podes editarlo con el servidor encendido y ejecutar `/canchon recargar`.

Valores importantes:

| Propiedad | Valor inicial | Funcion |
| --- | ---: | --- |
| `dailyLives` | 3 | Vidas disponibles cada dia |
| `dailyPlayMinutes` | 180 | Tiempo diario por jugador |
| `totemFailureChance` | 0.30 | Probabilidad de fallo del totem |
| `nuclearSpawnChance` | 0.01 | Probabilidad por comprobacion |
| `nuclearExplosionRadius` | 18 | Tamano de la explosion |
| `nuclearFuseTicks` | 60 | Tiempo del fusible nuclear, 3 segundos |
| `nuclearHealth` | 400 | Vida del creeper en puntos |
| `superEnchantLevel` | 255 | Encantamiento del nivel rojo |
| `specialMobChance` | 0.10 | Probabilidad total de que un zombie o esqueleto sea especial |

El radio nuclear 18 destruye bastante terreno. Conviene probarlo lejos de las construcciones y mantener respaldos automaticos.

## Compilar el codigo

Se necesita JDK 25. En Windows, dentro de la carpeta del proyecto:

```powershell
.\gradlew.bat build
```

El mod aparece en:

```text
build/libs/canchonhardcore-1.0.1.jar
```
