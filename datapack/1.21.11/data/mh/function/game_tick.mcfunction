execute unless entity @a[tag=mh_speedrunner] run function mh:abort

# Any speedrunner death => hunters win
execute as @a[tag=mh_speedrunner,limit=1] if score @s mh_deaths > #runnerDeathsBase mh_data run function mh:end_hunters_win_any

# Freeze countdown
execute if score #freeze mh_data matches 1.. run function mh:freeze_tick

# Update tracker by setting worldspawn to runner position (overworld only)
execute in minecraft:overworld as @a[tag=mh_speedrunner,limit=1] at @s run setworldspawn ~ ~ ~

# Goal checks (Paper-safe): check player's Dimension NBT
execute if score #goal mh_data matches 1 as @a[tag=mh_speedrunner,limit=1] if data entity @s {Dimension:"minecraft:the_nether"} run function mh:end_runner_win
execute if score #goal mh_data matches 2 as @a[tag=mh_speedrunner,limit=1] if data entity @s {Dimension:"minecraft:the_end"} run function mh:end_runner_win
# Dragon handled by advancement -> mh:end_runner_win_dragon
