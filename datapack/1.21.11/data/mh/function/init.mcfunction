scoreboard objectives add mh_start trigger
scoreboard objectives add mh_goal trigger
scoreboard objectives add mh_data dummy
scoreboard objectives add mh_deaths minecraft.custom:minecraft.deaths

scoreboard players set #state mh_data 0
scoreboard players set #phase mh_data 0
scoreboard players set #goal mh_data 2
scoreboard players set #freeze mh_data 0
scoreboard players set #wait mh_data 0
scoreboard players set #runnerDeathsBase mh_data 0

data modify storage mh:sys initialized set value 1b

tellraw @a [{"text":"[Manhunt] ","color":"gold"},{"text":"Inicializado (sin macros). ","color":"yellow"}]
tellraw @a [{"text":"[Manhunt] ","color":"gold"},{"text":"Start: /trigger mh_start | Meta: /trigger mh_goal set 1/2/3","color":"gray"}]
tellraw @a [{"text":"[Manhunt] ","color":"gold"},{"text":"Tip: si tu versión soporta locatorBar, apagalo manual: /gamerule locatorBar false","color":"dark_gray"}]
scoreboard players enable @a mh_start
scoreboard players enable @a mh_goal
