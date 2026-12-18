package az.healthchecker.catalog

import az.healthchecker.domain.tr

private val planted=setOf("squat","db_squat","db_goblet_squat","db_rdl","good_morning","db_deadlift","db_swing")

/** Keep feet fixed in the world when the authored side view rotates the shin around the knee. */
internal fun FigureMotion.guidedJoints(pose:FigurePose):Map<String,Pt> {
    val points=groundedJoints(pose).points
    if(id in setOf("calf_raise","db_calf_raise","single_calf_raise"))return points.mapValues { (key,p) ->
        if(key=="tn" || (key=="tf" && id!="single_calf_raise")) Pt(p.x,0f) else p
    }
    if(id !in planted || pose.front)return points
    val ankle=points.getValue("an")
    val offset=groundedJoints(frames.first()).points.getValue("an").x-ankle.x
    return points.mapValues { (name,p) ->
        when(name) {
            "tn","tf" -> Pt(ankle.x+offset+Body.FOOT,-pose.lift)
            else -> Pt(p.x+offset,p.y-ankle.y-pose.lift)
        }
    }
}

internal fun FigureMotion.phaseCue(index:Int):String {
    if(frames.size==1)return tr("Удерживайте позу","Hold this position")
    if(frames.size!=2)return directionCue(index)
    val first=index==0
    return when(id) {
        "squat","db_goblet_squat","db_squat","sumo_squat","db_sumo_squat" ->
            if(first)tr("Согните колени и опустите таз","Bend your knees and lower your hips") else tr("Выпрямите ноги и встаньте","Straighten your legs and stand up")
        "pushup","wide_pushup","diamond_pushup","knee_pushup","incline_pushup","wall_pushup","decline_pushup" ->
            if(first)tr("Согните локти, приблизьте грудь к опоре","Bend your elbows and lower your chest") else tr("Оттолкнитесь от опоры","Press back up")
        "glute_bridge","single_leg_bridge","db_glute_bridge","hip_thrust_sofa" ->
            if(first)tr("Поднимите таз","Lift your hips") else tr("Плавно опустите таз","Lower your hips slowly")
        "db_biceps_curl","db_hammer_curl" ->
            if(first)tr("Согните локти и поднимите гантели","Bend your elbows to lift the weights") else tr("Плавно опустите гантели","Lower the weights slowly")
        "jumping_jacks","step_jacks" ->
            if(first)tr("Ноги врозь, руки вверх","Feet apart, arms up") else tr("Ноги вместе, руки вниз","Feet together, arms down")
        "calf_raise","db_calf_raise","single_calf_raise" ->
            if(first)tr("Поднимите пятки","Lift your heels") else tr("Опустите пятки","Lower your heels")
        "db_shoulder_press","db_floor_press" ->
            if(first)tr("Выжмите гантели вверх","Press the weights up") else tr("Согните локти, опустите гантели","Bend your elbows and lower the weights")
        "db_lateral_raise","db_front_raise" ->
            if(first)tr("Поднимите руки до уровня плеч","Raise your arms to shoulder height") else tr("Плавно опустите руки","Lower your arms slowly")
        "forward_lunge","reverse_lunge","split_squat","db_lunge","db_reverse_lunge" ->
            if(first)tr("Согните колени, опуститесь в выпад","Bend your knees into a lunge") else tr("Вернитесь в исходную стойку","Return to the starting stance")
        "db_deadlift" -> if(first)tr("Выпрямитесь и поднимите гантели","Stand up with the weights") else tr("Отведите таз назад и опустите гантели","Hinge back and lower the weights")
        "db_rdl","good_morning" ->
            if(first)tr("Отведите таз назад, наклоните корпус","Move your hips back and hinge forward") else tr("Выпрямитесь за счёт движения таза","Drive your hips forward to stand")
        else -> directionCue(index)
    }
}
/** Describe the vertical part of the actual authored transition. Horizontal left/right depends on the camera. */
private fun FigureMotion.directionCue(index:Int):String {
    val next=(index+1)%frames.size
    val currentPose=frames[index]
    val target=frames[next]
    val generic=if(next==0)tr("Вернитесь в исходную позу","Return to the starting position")
        else tr("Перейдите к позе ","Move to pose ")+(next+1)
    if(currentPose.front!=target.front)return generic
    val from=guidedJoints(currentPose)
    val to=guidedJoints(target)
    fun dy(key:String)=to.getValue(key).y-from.getValue(key).y
    val key=listOf("hip","wn","wf","kn","kf","an","af","neck").maxBy { kotlin.math.abs(dy(it)) }
    val delta=dy(key)
    if(kotlin.math.abs(delta)<0.13f)return generic
    val up=delta<0f
    val part=when(key.first()) {
        'w' -> if(dy("wn")*dy("wf")>0.015f)tr("руки","your arms") else tr("руку","your arm")
        'k' -> if(dy("kn")*dy("kf")>0.015f)tr("колени","your knees") else tr("колено","your knee")
        'a' -> if(dy("an")*dy("af")>0.015f)tr("ноги","your legs") else tr("ногу","your leg")
        'h' -> tr("таз","your hips")
        else -> tr("корпус","your torso")
    }
    return (if(up)tr("Поднимите ","Raise ") else tr("Опустите ","Lower "))+part
}
