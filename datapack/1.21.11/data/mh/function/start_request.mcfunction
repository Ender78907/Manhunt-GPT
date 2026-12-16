function mh:reset_soft

# Clear inventories and reset advancements immediately on /trigger mh_start
clear @a
advancement revoke @a everything

scoreboard players set #state mh_data 1
scoreboard players set #phase mh_data 0
scoreboard players set #wait mh_data 10

# Force everyone into OVERWORLD first (staging)
execute in minecraft:overworld run tp @a 0 70 0
