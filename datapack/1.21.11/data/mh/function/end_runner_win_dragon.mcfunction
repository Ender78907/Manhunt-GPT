execute unless score #state mh_data matches 2 run return 0
execute unless score #goal mh_data matches 3 run return 0
tellraw @a [{"text":"[Manhunt] ","color":"gold"},{"text":"¡Speedrunner ganó!","color":"dark_purple"},{"text":" (mató al Dragón)","color":"gray"}]
function mh:reset
