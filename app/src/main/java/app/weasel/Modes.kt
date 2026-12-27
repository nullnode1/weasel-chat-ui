package app.weasel

val modes=linkedMapOf("simple" to "Hızlı","chat" to "Otomatik","normal" to "Web","deep" to "Derin")
val symbols=listOf("bolt","auto","globe","layers")
fun migrate(mode:String)=when(mode){
    "simple","mini"->"simple"
    "deep","compare","person"->"deep"
    "normal","site"->"normal"
    else->"chat"
}
