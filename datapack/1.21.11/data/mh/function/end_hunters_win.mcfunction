execute unless score #state mh_data matches 2 run return 0
tellraw @a [{"text":"[Manhunt] ","color":"gold"},{"text":"¡Hunters ganaron!","color":"red"},{"text":" (mataron al speedrunner)","color":"gray"}]
function mh:reset
