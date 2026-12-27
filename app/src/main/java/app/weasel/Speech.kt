package app.weasel
val voiceTags="tr-TR en-US de-DE fr-FR es-ES it-IT pt-BR nl-NL pl-PL ru-RU uk-UA ar-SA fa-IR hi-IN ja-JP zh-CN ko-KR az-AZ sv-SE id-ID".split(" ")
val replayLabels="Tekrar dinle|Play again|Noch einmal anhören|Réécouter|Volver a escuchar|Riascolta|Ouvir novamente|Opnieuw luisteren|Odtwórz ponownie|Прослушать ещё раз|Прослухати ще раз|استمع مجددًا|پخش دوباره|फिर से सुनें|もう一度聞く|重新播放|다시 듣기|Yenidən dinlə|Lyssna igen|Putar lagi".split('|')
val voiceLabels="Konuşma dili|Voice language|Sprache für Gespräche|Langue de conversation|Idioma de voz|Lingua della conversazione|Idioma da voz|Spreektaal|Język rozmowy|Язык разговора|Мова розмови|لغة المحادثة|زبان مکالمه|बातचीत की भाषा|会話の言語|对话语言|대화 언어|Danışıq dili|Samtalsspråk|Bahasa percakapan".split('|')
fun speechParts(text:String):List<String>{
    val parts=mutableListOf<String>()
    var start=0
    while(start<text.length){
        var end=minOf(start+340,text.length)
        if(end<text.length){
            val segment=text.substring(start,end)
            val stop=segment.lastIndexOfAny(".!?。！？؟।\n".toCharArray()).takeIf{it>=65}
                ?:segment.lastIndexOf(' ').takeIf{it>=65}
            if(stop!=null)end=start+stop+1
            if(text[end-1].isHighSurrogate())end--
        }
        text.substring(start,end).trim().takeIf{it.isNotBlank()}?.let{parts.add(it)}
        start=end
    }
    return parts
}
