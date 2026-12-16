# Create a marker in the overworld and spread around (0,0) in range 1,000,000
execute in minecraft:overworld run summon minecraft:marker 0 70 0 {Tags:["mh_origin"]}
execute in minecraft:overworld run spreadplayers 0 0 0 1000000 false @e[type=minecraft:marker,tag=mh_origin,limit=1]

# Queue all players for staggered TP to the marker
tag @a add mh_tpqueue

scoreboard players set #phase mh_data 1
tellraw @a [{"text":"[Manhunt] ","color":"gold"},{"text":"Punto random (rango 1,000,000). TP por turnos...","color":"yellow"}]
