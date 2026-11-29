# Espera 3 segundos después de entrar, para que el jugador ya vea la pantalla
execute as @a[tag=!mb_conocido] run scoreboard players add @s mb_t 1
execute as @a[tag=!mb_conocido,scores={mb_t=60..}] at @s run function mundobros:primera_vez
execute as @a[tag=mb_conocido,scores={mb_salidas=1..}] run scoreboard players add @s mb_t 1
execute as @a[tag=mb_conocido,scores={mb_salidas=1..,mb_t=60..}] at @s run function mundobros:regreso