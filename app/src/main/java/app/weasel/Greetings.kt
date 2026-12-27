package app.weasel

private val greetings="""
Günaydın|İyi öğlenler|İyi günler|İyi akşamlar|İyi geceler|Bugün ne yapıyoruz?
Good morning|Good afternoon|Good afternoon|Good evening|Hello|What are we working on today?
Guten Morgen|Mahlzeit|Guten Tag|Guten Abend|Hallo|Was machen wir heute?
Bonjour|Bonjour|Bon après-midi|Bonsoir|Bonsoir|Que fait-on aujourd’hui ?
Buenos días|Buen día|Buenas tardes|Buenas noches|Hola|¿Qué hacemos hoy?
Buongiorno|Buongiorno|Buon pomeriggio|Buonasera|Ciao|Cosa facciamo oggi?
Bom dia|Boa tarde|Boa tarde|Boa noite|Olá|O que vamos fazer hoje?
Goedemorgen|Goedemiddag|Goedemiddag|Goedenavond|Hallo|Wat gaan we vandaag doen?
Dzień dobry|Dzień dobry|Dzień dobry|Dobry wieczór|Cześć|Co dziś robimy?
Доброе утро|Добрый день|Добрый день|Добрый вечер|Привет|Чем займёмся сегодня?
Доброго ранку|Добрий день|Добрий день|Добрий вечір|Привіт|Що робимо сьогодні?
صباح الخير|طاب يومك|مساء الخير|مساء الخير|مرحبًا|ماذا سنفعل اليوم؟
صبح بخیر|ظهر بخیر|عصر بخیر|شب بخیر|سلام|امروز چه کار کنیم؟
सुप्रभात|नमस्ते|नमस्ते|शुभ संध्या|नमस्ते|आज क्या करें?
おはようございます|こんにちは|こんにちは|こんばんは|こんばんは|今日は何をしましょうか？
早上好|中午好|下午好|晚上好|你好|今天做点什么？
좋은 아침이에요|안녕하세요|안녕하세요|좋은 저녁이에요|안녕하세요|오늘은 무엇을 할까요?
Sabahın xeyir|Günortan xeyir|Günün xeyir|Axşamın xeyir|Salam|Bu gün nə edirik?
God morgon|God dag|God eftermiddag|God kväll|Hej|Vad gör vi idag?
Selamat pagi|Selamat siang|Selamat sore|Selamat malam|Halo|Apa yang kita lakukan hari ini?
""".trim().lines().map{it.split('|')}
fun welcome(language:Int,hour:Int,name:String):String{
    val row=greetings.getOrElse(language){greetings[0]}
    val label=row[when(hour){in 5..11->0;in 12..13->1;in 14..17->2;in 18..22->3;else->4}]
    if(name.isBlank())return label+"\n"+row.last()
    return when(language){11,12->"$label، $name";16->"$name 님, $label";14->"$name、$label";15->"$label，$name";else->"$label, $name"}
}
