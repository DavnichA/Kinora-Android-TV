package app.kinora.tv

import java.util.Locale

/** Interface languages, the same as in Kinora for computers. */
enum class Lang(val code: String, val nativeName: String) {
    EN("en", "English"),
    RU("ru", "Русский"),
    UK("uk", "Українська"),
    ES("es", "Español"),
    FR("fr", "Français"),
    DE("de", "Deutsch"),
    PT("pt", "Português"),
    IT("it", "Italiano"),
    ZH("zh", "中文"),
    JA("ja", "日本語");

    companion object {
        fun of(code: String?): Lang? = entries.find { it.code == code?.lowercase()?.split('-', '_')?.first() }
        fun system(): Lang = of(Locale.getDefault().language) ?: EN
    }
}

/** One text per language, in the order of [Lang]. */
enum class K(private vararg val texts: String) {
    Recent("Recent", "Недавние", "Нещодавні", "Recientes", "Récents", "Zuletzt", "Recentes", "Recenti", "最近播放", "最近使った項目"),
    Clear("Clear", "Очистить", "Очистити", "Borrar", "Effacer", "Leeren", "Limpar", "Svuota", "清空", "消去"),
    Playlist("Playlist", "Плейлист", "Плейлист", "Lista", "Playlist", "Playlist", "Playlist", "Playlist", "播放列表", "プレイリスト"),
    Subtitles("Subtitles", "Субтитры", "Субтитри", "Subtítulos", "Sous-titres", "Untertitel", "Legendas", "Sottotitoli", "字幕", "字幕"),
    Off("Off", "Выкл.", "Вимк.", "No", "Désactivé", "Aus", "Desligado", "No", "关闭", "オフ"),
    Speed("Speed", "Скорость", "Швидкість", "Velocidad", "Vitesse", "Tempo", "Velocidade", "Velocità", "速度", "速度"),
    Info("Video information", "Информация о видео", "Інформація про відео", "Información del vídeo", "Infos sur la vidéo", "Videoinformationen", "Informações do vídeo", "Informazioni sul video", "视频信息", "動画の情報"),
    Settings("Settings", "Настройки", "Налаштування", "Ajustes", "Réglages", "Einstellungen", "Configurações", "Impostazioni", "设置", "設定"),
    Previous("Previous", "Предыдущее", "Попереднє", "Anterior", "Précédent", "Zurück", "Anterior", "Precedente", "上一个", "前へ"),
    NextItem("Next", "Следующее", "Наступне", "Siguiente", "Suivant", "Weiter", "Próximo", "Successivo", "下一个", "次へ"),
    Language("Language", "Язык", "Мова", "Idioma", "Langue", "Sprache", "Idioma", "Lingua", "语言", "言語"),
    LangAuto("System", "Системный", "Системна", "Sistema", "Système", "System", "Sistema", "Sistema", "跟随系统", "システム"),
    Resume("Continue where I left off", "Продолжать с места остановки", "Продовжувати з місця зупинки", "Continuar donde lo dejé", "Reprendre où je me suis arrêté", "An letzter Stelle fortsetzen", "Continuar de onde parei", "Riprendi da dove ho interrotto", "从上次位置继续播放", "前回の位置から再生"),
    DynamicRange("Dynamic range", "Динамический диапазон", "Динамічний діапазон", "Rango dinámico", "Plage dynamique", "Dynamikumfang", "Faixa dinâmica", "Gamma dinamica", "动态范围", "ダイナミックレンジ"),
    Profile("profile", "профиль", "профіль", "perfil", "profil", "Profil", "perfil", "profilo", "配置", "プロファイル"),
    Output("On this screen", "На этом экране", "На цьому екрані", "En esta pantalla", "Sur cet écran", "Auf diesem Bildschirm", "Nesta tela", "Su questo schermo", "在此屏幕上", "この画面での表示"),
    OutputTone("converted to SDR", "преобразовано в SDR", "перетворено на SDR", "convertido a SDR", "converti en SDR", "in SDR umgewandelt", "convertido para SDR", "convertito in SDR", "已转换为 SDR", "SDR に変換"),
    Resolution("Resolution", "Разрешение", "Роздільність", "Resolución", "Résolution", "Auflösung", "Resolução", "Risoluzione", "分辨率", "解像度"),
    FrameRate("Frame rate", "Частота кадров", "Частота кадрів", "Fotogramas por segundo", "Images par seconde", "Bildrate", "Taxa de quadros", "Frequenza fotogrammi", "帧率", "フレームレート"),
    VideoCodec("Video codec", "Видеокодек", "Відеокодек", "Códec de vídeo", "Codec vidéo", "Videocodec", "Codec de vídeo", "Codec video", "视频编码", "映像コーデック"),
    Color("Colour", "Цвет", "Колір", "Color", "Couleur", "Farbe", "Cor", "Colore", "色彩", "色"),
    Peak("Peak brightness", "Пиковая яркость", "Пікова яскравість", "Brillo máximo", "Luminosité maximale", "Spitzenhelligkeit", "Brilho máximo", "Luminosità di picco", "峰值亮度", "最大輝度"),
    Nits("nits", "нит", "ніт", "nits", "nits", "Nits", "nits", "nit", "尼特", "ニト"),
    Decoder("Decoding", "Декодирование", "Декодування", "Decodificación", "Décodage", "Dekodierung", "Decodificação", "Decodifica", "解码", "デコード"),
    Hardware("hardware", "аппаратное", "апаратне", "hardware", "matériel", "Hardware", "hardware", "hardware", "硬件", "ハードウェア"),
    Software("software", "программное", "програмне", "software", "logiciel", "Software", "software", "software", "软件", "ソフトウェア"),
    Container("Container", "Контейнер", "Контейнер", "Contenedor", "Conteneur", "Container", "Contêiner", "Contenitore", "容器", "コンテナ"),
    FileSize("File size", "Размер файла", "Розмір файлу", "Tamaño", "Taille du fichier", "Dateigröße", "Tamanho", "Dimensione file", "文件大小", "ファイルサイズ"),
    Location("Location", "Расположение", "Розташування", "Ubicación", "Emplacement", "Speicherort", "Local", "Posizione", "位置", "場所"),
    Bit("bit", "бит", "біт", "bits", "bits", "Bit", "bits", "bit", "位", "ビット"),
    VideoTrack("Video track", "Видеодорожка", "Відеодоріжка", "Pista de vídeo", "Piste vidéo", "Videospur", "Faixa de vídeo", "Traccia video", "视频轨道", "映像トラック"),
    AudioTrack("Audio track", "Аудиодорожка", "Аудіодоріжка", "Pista de audio", "Piste audio", "Tonspur", "Faixa de áudio", "Traccia audio", "音频轨道", "音声トラック"),
    Aspect("Aspect ratio", "Соотношение сторон", "Співвідношення сторін", "Relación de aspecto", "Format d'image", "Seitenverhältnis", "Proporção da tela", "Proporzioni", "宽高比", "アスペクト比"),
    Picture("Picture", "Изображение", "Зображення", "Imagen", "Image", "Bild", "Imagem", "Immagine", "画面", "画質"),
    Size("Size", "Размер", "Розмір", "Tamaño", "Taille", "Größe", "Tamanho", "Dimensione", "大小", "サイズ"),
    AsIs("Original", "Обычное", "Звичайне", "Original", "Original", "Original", "Original", "Originale", "原始", "元のまま"),
    ErrPlay("Could not play", "Не удалось воспроизвести", "Не вдалося відтворити", "No se pudo reproducir", "Lecture impossible de", "Wiedergabe nicht möglich:", "Não foi possível reproduzir", "Impossibile riprodurre", "无法播放", "再生できません"),
    Connecting("Connecting…", "Подключение…", "Підключення…", "Conectando…", "Connexion…", "Verbinden…", "Conectando…", "Connessione…", "正在连接…", "接続中…"),
    PlayPause("Play / pause", "Пуск / пауза", "Пуск / пауза", "Reproducir / pausa", "Lecture / pause", "Wiedergabe / Pause", "Reproduzir / pausar", "Play / pausa", "播放 / 暂停", "再生 / 一時停止"),
    Storage("Storage", "Память устройства", "Пам'ять пристрою", "Almacenamiento", "Stockage", "Speicher", "Armazenamento", "Memoria", "存储空间", "ストレージ"),
    OnThisTv("On this device", "На этом устройстве", "На цьому пристрої", "En este dispositivo", "Sur cet appareil", "Auf diesem Gerät", "Neste dispositivo", "Su questo dispositivo", "此设备", "このデバイス"),
    Network("Network", "Сеть", "Мережа", "Red", "Réseau", "Netzwerk", "Rede", "Rete", "网络", "ネットワーク"),
    Searching("Searching the network…", "Поиск в сети…", "Пошук у мережі…", "Buscando en la red…", "Recherche sur le réseau…", "Netzwerk wird durchsucht…", "Procurando na rede…", "Ricerca nella rete…", "正在搜索网络…", "ネットワークを検索中…"),
    AddServer("Add network folder", "Добавить сетевую папку", "Додати мережеву папку", "Añadir carpeta de red", "Ajouter un dossier réseau", "Netzwerkordner hinzufügen", "Adicionar pasta de rede", "Aggiungi cartella di rete", "添加网络文件夹", "ネットワークフォルダーを追加"),
    Address("Computer address, for example 192.168.1.5", "Адрес компьютера, например 192.168.1.5", "Адреса комп'ютера, наприклад 192.168.1.5", "Dirección del equipo, p. ej. 192.168.1.5", "Adresse de l'ordinateur, p. ex. 192.168.1.5", "Adresse des Computers, z. B. 192.168.1.5", "Endereço do computador, ex.: 192.168.1.5", "Indirizzo del computer, es. 192.168.1.5", "计算机地址，例如 192.168.1.5", "コンピューターのアドレス（例: 192.168.1.5）"),
    User("User name", "Имя пользователя", "Ім'я користувача", "Usuario", "Nom d'utilisateur", "Benutzername", "Usuário", "Nome utente", "用户名", "ユーザー名"),
    Password("Password", "Пароль", "Пароль", "Contraseña", "Mot de passe", "Passwort", "Senha", "Password", "密码", "パスワード"),
    Connect("Connect", "Подключиться", "Під'єднатися", "Conectar", "Se connecter", "Verbinden", "Conectar", "Connetti", "连接", "接続"),
    SignIn("This computer asks for a user name and password", "Этот компьютер просит имя пользователя и пароль", "Цей комп'ютер просить ім'я користувача та пароль", "Este equipo pide usuario y contraseña", "Cet ordinateur demande un nom d'utilisateur et un mot de passe", "Dieser Computer verlangt Benutzername und Passwort", "Este computador pede usuário e senha", "Questo computer richiede nome utente e password", "此计算机需要用户名和密码", "ユーザー名とパスワードが必要です"),
    SignInFailed("The user name or password was not accepted. On a Mac, also turn on Windows File Sharing for this user: Sharing → File Sharing → Options.", "Имя или пароль не приняты. На Mac также включите для этого пользователя «Общий доступ к файлам Windows»: Общий доступ → Общий доступ к файлам → Параметры.", "Ім'я або пароль не прийнято. На Mac також увімкніть для цього користувача спільний доступ до файлів Windows у параметрах спільного доступу до файлів.", "No se aceptó el usuario o la contraseña. En un Mac, activa también el uso compartido de archivos de Windows para este usuario en las opciones de Compartir archivos.", "Nom d'utilisateur ou mot de passe refusé. Sur un Mac, activez aussi le partage de fichiers Windows pour cet utilisateur dans les options du partage de fichiers.", "Benutzername oder Passwort wurde nicht akzeptiert. Auf einem Mac außerdem die Windows-Dateifreigabe für diesen Benutzer in den Optionen der Dateifreigabe einschalten.", "Usuário ou senha não aceitos. No Mac, ative também o compartilhamento de arquivos do Windows para este usuário nas opções de Compartilhamento de Arquivos.", "Nome utente o password non accettati. Su un Mac attiva anche la condivisione file Windows per questo utente nelle opzioni di Condivisione file.", "用户名或密码未被接受。在 Mac 上，还需在“文件共享”的选项中为此用户打开 Windows 文件共享。", "ユーザー名またはパスワードが受け付けられませんでした。Mac では「ファイル共有」のオプションで、このユーザーの Windows ファイル共有もオンにしてください。"),
    Forget("Remove from the list", "Удалить из списка", "Видалити зі списку", "Quitar de la lista", "Retirer de la liste", "Aus der Liste entfernen", "Remover da lista", "Rimuovi dall'elenco", "从列表中移除", "リストから削除"),
    Empty("No videos here", "Здесь нет видео", "Тут немає відео", "No hay vídeos aquí", "Aucune vidéo ici", "Keine Videos vorhanden", "Nenhum vídeo aqui", "Nessun video qui", "此处没有视频", "動画がありません"),
    ErrOpen("Could not open", "Не удалось открыть", "Не вдалося відкрити", "No se pudo abrir", "Ouverture impossible", "Öffnen nicht möglich", "Não foi possível abrir", "Impossibile aprire", "无法打开", "開けません"),
    Retry("Try again", "Повторить", "Повторити", "Reintentar", "Réessayer", "Erneut versuchen", "Tentar de novo", "Riprova", "重试", "再試行"),
    AllowFiles("Allow access to files", "Разрешить доступ к файлам", "Дозволити доступ до файлів", "Permitir acceso a los archivos", "Autoriser l'accès aux fichiers", "Zugriff auf Dateien erlauben", "Permitir acesso aos arquivos", "Consenti l'accesso ai file", "允许访问文件", "ファイルへのアクセスを許可"),
    AllowNote("Needed to show videos on USB drives", "Нужно, чтобы показать видео на USB-дисках", "Потрібно, щоб показати відео на USB-дисках", "Necesario para ver vídeos en unidades USB", "Nécessaire pour voir les vidéos des clés USB", "Nötig, um Videos auf USB-Laufwerken zu zeigen", "Necessário para mostrar vídeos em unidades USB", "Serve per mostrare i video sulle unità USB", "用于显示 USB 驱动器上的视频", "USB ドライブの動画を表示するために必要です"),
    NoVideoDecoder("This device cannot play this video format", "Устройство не поддерживает этот формат видео", "Пристрій не підтримує цей формат відео", "Este dispositivo no admite este formato de vídeo", "Cet appareil ne lit pas ce format vidéo", "Dieses Gerät unterstützt dieses Videoformat nicht", "Este dispositivo não suporta este formato de vídeo", "Il dispositivo non supporta questo formato video", "此设备不支持该视频格式", "この動画形式には対応していません"),
    NoAudioDecoder("This device cannot play this sound format", "Устройство не поддерживает этот формат звука", "Пристрій не підтримує цей формат звуку", "Este dispositivo no admite este formato de audio", "Cet appareil ne lit pas ce format audio", "Dieses Gerät unterstützt dieses Tonformat nicht", "Este dispositivo não suporta este formato de áudio", "Il dispositivo non supporta questo formato audio", "此设备不支持该音频格式", "この音声形式には対応していません"),
    Fit("Whole picture", "Картинка целиком", "Картинка повністю", "Imagen completa", "Image entière", "Ganzes Bild", "Imagem inteira", "Immagine intera", "完整画面", "全体を表示"),
    Zoom("Fill, cut the edges", "Заполнить, обрезав края", "Заповнити, обрізавши краї", "Llenar, recortar bordes", "Remplir, rogner les bords", "Füllen, Ränder abschneiden", "Preencher, cortar bordas", "Riempi, taglia i bordi", "填充并裁剪边缘", "端を切って拡大"),
    Stretch("Stretch", "Растянуть", "Розтягнути", "Estirar", "Étirer", "Strecken", "Esticar", "Allunga", "拉伸", "引き伸ばす"),
    SubSize("Subtitle size", "Размер субтитров", "Розмір субтитрів", "Tamaño de subtítulos", "Taille des sous-titres", "Untertitelgröße", "Tamanho das legendas", "Dimensione sottotitoli", "字幕大小", "字幕のサイズ"),
    SubBack("Dark background under subtitles", "Тёмный фон под субтитрами", "Темне тло під субтитрами", "Fondo oscuro en los subtítulos", "Fond sombre sous les sous-titres", "Dunkler Hintergrund für Untertitel", "Fundo escuro nas legendas", "Sfondo scuro sotto i sottotitoli", "字幕使用深色背景", "字幕の背景を暗くする"),
    On("On", "Вкл.", "Увімк.", "Sí", "Activé", "Ein", "Ligado", "Sì", "开启", "オン"),
    Files("Files", "Файлы", "Файли", "Archivos", "Fichiers", "Dateien", "Arquivos", "File", "文件", "ファイル");

    fun text(lang: Lang): String = texts[lang.ordinal]

    companion object {
        internal val complete get() = entries.all { k -> k.texts.size == Lang.entries.size && k.texts.none { it.isEmpty() } }
    }
}
