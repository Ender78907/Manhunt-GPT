execute if entity @e[type=minecraft:marker,tag=mh_origin,limit=1] run tp @a[tag=mh_hunter] @e[type=minecraft:marker,tag=mh_origin,limit=1]
scoreboard players remove #freeze mh_data 1
execute if score #freeze mh_data matches 0 run function mh:unfreeze
