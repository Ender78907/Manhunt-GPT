# Set spawnpoint for everyone at the random point
execute at @e[type=minecraft:marker,tag=mh_origin,limit=1] run spawnpoint @a ~ ~ ~

# Inventories are cleared at /trigger mh_start now
# Heal everyone + fill hunger/saturation (instant effects)
effect give @a minecraft:instant_health 1 255 true
effect give @a minecraft:saturation 1 255 true

# Roles
tag @a remove mh_speedrunner
tag @a remove mh_hunter
tag @a add mh_hunter
tag @a[sort=random,limit=1] add mh_speedrunner
tag @a[tag=mh_speedrunner] remove mh_hunter

# Snapshot runner deaths so ANY death later ends the game
execute store result score #runnerDeathsBase mh_data run scoreboard players get @a[tag=mh_speedrunner,limit=1] mh_deaths

# Give hunter compass (normal compass; we'll update worldspawn to track runner in overworld)
item replace entity @a[tag=mh_hunter] hotbar.8 with minecraft:compass[minecraft:custom_name='{"text":"Tracker","italic":false}']

# Revoke advancements so it can repeat
advancement revoke @a only mh:hunters_win
advancement revoke @a only mh:dragon_win

# Freeze hunters 20s
scoreboard players set #freeze mh_data 400
effect give @a[tag=mh_hunter] minecraft:slowness 20 255 true
effect give @a[tag=mh_hunter] minecraft:mining_fatigue 20 255 true


scoreboard players set #state mh_data 2
scoreboard players set #phase mh_data 0

tellraw @a [{"text":"[Manhunt] ","color":"gold"},{"text":"¡Arrancó!","color":"green"},{"text":" Hunters freezeados 20s.","color":"yellow"}]
tellraw @a [{"text":"[Manhunt] Speedrunner: ","color":"gold"},{"selector":"@a[tag=mh_speedrunner,limit=1]","color":"aqua"}]
tellraw @a [{"text":"[Manhunt] Tracker: apunta al runner en OVERWORLD (usa worldspawn). En Nether/End puede no apuntar.","color":"dark_gray"}]
