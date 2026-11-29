tag @s add mb_conocido
scoreboard players set @s mb_t 0
scoreboard players set @s mb_salidas 0
title @s times 15 90 30
title @s subtitle [{"text":"Bienvenido, ","color":"white"},{"selector":"@s","color":"yellow"}]
title @s title {"text":"Mundo Bros","color":"gold","bold":true}
playsound minecraft:ui.toast.challenge_complete master @s ~ ~ ~ 0.8 1
tellraw @a [{"text":"[Mundo Bros] ","color":"gold"},{"selector":"@s","color":"green"},{"text":" llegó por primera vez. ¡Denle la bienvenida!","color":"white"}]
tellraw @s [{"text":"[Mundo Bros] ","color":"gold"},{"text":"Te dejé la guía en el inventario. Ábrela con ","color":"white"},{"keybind":"key.mundobros.guia","color":"yellow"},{"text":" o con el botón de libro del inventario.","color":"white"}]
give @s mundobros:guia
give @s minecraft:wooden_axe
give @s minecraft:wooden_pickaxe
give @s minecraft:bread 16
give @s minecraft:torch 32