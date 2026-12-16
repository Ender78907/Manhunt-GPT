execute unless data storage mh:sys initialized run function mh:init

scoreboard players enable @a mh_start
scoreboard players enable @a mh_goal

# Goal selection
execute as @a[scores={mh_goal=1}] run function mh:set_goal_nether
execute as @a[scores={mh_goal=2}] run function mh:set_goal_end
execute as @a[scores={mh_goal=3}] run function mh:set_goal_dragon

# Start request (only if idle)
execute if score #state mh_data matches 0 run execute as @a[scores={mh_start=1..},limit=1,sort=nearest] run function mh:start_request
scoreboard players set @a[scores={mh_start=1..}] mh_start 0

# Starting phases
execute if score #state mh_data matches 1 run function mh:starting_tick

# Running
execute if score #state mh_data matches 2 run function mh:game_tick
