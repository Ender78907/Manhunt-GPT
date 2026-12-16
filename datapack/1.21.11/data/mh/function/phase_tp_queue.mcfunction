execute if entity @a[tag=mh_tpqueue] run tp @a[tag=mh_tpqueue,limit=1,sort=arbitrary] @e[type=minecraft:marker,tag=mh_origin,limit=1]
tag @a[tag=mh_tpqueue,limit=1,sort=arbitrary] remove mh_tpqueue
execute unless entity @a[tag=mh_tpqueue] run function mh:tp_done
