execute if score #phase mh_data matches 0 run function mh:phase_pre_random
execute if score #phase mh_data matches 1 run function mh:phase_tp_queue
execute if score #phase mh_data matches 2 run function mh:phase_wait_after_tp
execute if score #phase mh_data matches 3 run function mh:phase_setup_roles
