kill @e[type=minecraft:marker,tag=mh_origin]
tag @a remove mh_tpqueue
effect clear @a
tag @a remove mh_speedrunner
tag @a remove mh_hunter
scoreboard players set #freeze mh_data 0
scoreboard players set #wait mh_data 0
scoreboard players set #phase mh_data 0
scoreboard players set #state mh_data 0
