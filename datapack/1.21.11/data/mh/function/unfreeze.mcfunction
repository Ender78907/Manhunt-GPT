effect clear @a[tag=mh_hunter] minecraft:slowness
effect clear @a[tag=mh_hunter] minecraft:mining_fatigue
tellraw @a [{"text":"[Manhunt] ","color":"gold"},{"text":"Hunters liberados.","color":"green"}]
kill @e[type=minecraft:marker,tag=mh_origin]
