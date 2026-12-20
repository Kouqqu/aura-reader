package com.aura.reader.ui.theme

private fun Strings.localized(
    ru: String,
    en: String,
    uk: String = ru,
    be: String = ru,
    pl: String = en,
    cs: String = en,
    he: String = en
): String = when (this) {
    is RuStrings -> ru
    is UkStrings -> uk
    is BeStrings -> be
    is PlStrings -> pl
    is CsStrings -> cs
    is HeStrings -> he
    else -> en
}

// Book profile & library dialogs
val Strings.personalNoteTitle: String
    get() = localized(
        ru = "Личная заметка",
        en = "Personal note",
        uk = "Особиста нотатка",
        be = "Асабістая нататка",
        pl = "Notatka osobista",
        cs = "Osobní poznámka",
        he = "הערה אישית"
    )

val Strings.personalNotePlaceholder: String
    get() = localized(
        ru = "Ваши мысли, впечатления или заметка о книге…",
        en = "Your thoughts, impressions, or a note about the book…",
        uk = "Ваші думки, враження або нотатка про книгу…",
        be = "Вашы думкі, уражанні ці нататка пра кнігу…",
        pl = "Twoje myśli, wrażenia lub notatka o książce…",
        cs = "Vaše myšlenky, dojmy nebo poznámka ke knize…",
        he = "המחשבות, הרשמים או ההערות שלך על הספר…"
    )

val Strings.inFavorites: String
    get() = localized(
        ru = "В избранном",
        en = "In favorites",
        uk = "В обраному",
        be = "У абраным",
        pl = "W ulubionych",
        cs = "V oblíbených",
        he = "במועדפים"
    )

val Strings.userCollectionsLabel: String
    get() = localized(
        ru = "Пользовательские коллекции",
        en = "Custom collections",
        uk = "Користувацькі колекції",
        be = "Карыстальніцкія калекцыі",
        pl = "Własne kolekcje",
        cs = "Vlastní sbírky",
        he = "אוספים מותאמים אישית"
    )

// Cover search
val Strings.coverSearchTitleAndAuthor: String
    get() = localized(
        ru = "Название + Автор",
        en = "Title + Author",
        uk = "Назва + Автор",
        be = "Назва + Аўтар",
        pl = "Tytuł + Autor",
        cs = "Název + Autor",
        he = "כותר + מחבר"
    )

val Strings.coverSearchTitleOnly: String
    get() = localized(
        ru = "Только название",
        en = "Title only",
        uk = "Лише назва",
        be = "Толькі назва",
        pl = "Tylko tytuł",
        cs = "Pouze název",
        he = "כותר בלבד"
    )

val Strings.coverSearchAuthorOnly: String
    get() = localized(
        ru = "Автор",
        en = "Author",
        uk = "Автор",
        be = "Аўтар",
        pl = "Autor",
        cs = "Autor",
        he = "מחבר"
    )

// Vocabulary & Bookmarks/Quotes
val Strings.vocabReviewAgain: String
    get() = localized(
        ru = "Повторить",
        en = "Review",
        uk = "Повторити",
        be = "Паўтарыць",
        pl = "Powtórz",
        cs = "Opakovat",
        he = "לחזור"
    )

val Strings.vocabKnowIt: String
    get() = localized(
        ru = "Знаю",
        en = "Know it",
        uk = "Знаю",
        be = "Ведаю",
        pl = "Znam",
        cs = "Umím",
        he = "יודע"
    )

val Strings.vocabSearchPlaceholder: String
    get() = localized(
        ru = "Поиск слова или книги…",
        en = "Search word or book…",
        uk = "Пошук слова або книги…",
        be = "Пошук слова ці кнігі…",
        pl = "Szukaj słowa lub książki…",
        cs = "Hledat slovo nebo knihu…",
        he = "חיפוש מילה או ספר…"
    )

val Strings.vocabAllBooks: String
    get() = localized(
        ru = "Все книги",
        en = "All books",
        uk = "Усі книги",
        be = "Усе кнігі",
        pl = "Wszystkie książki",
        cs = "Všechny knihy",
        he = "כל הספרים"
    )

fun Strings.vocabAllCount(count: Int): String = localized(
    ru = "Все ($count)",
    en = "All ($count)",
    uk = "Усі ($count)",
    be = "Усе ($count)",
    pl = "Wszystkie ($count)",
    cs = "Vše ($count)",
    he = "הכל ($count)"
)

fun Strings.vocabLearningCount(count: Int): String = localized(
    ru = "Учу ($count)",
    en = "Learning ($count)",
    uk = "Вчу ($count)",
    be = "Вучу ($count)",
    pl = "W nauce ($count)",
    cs = "Učím se ($count)",
    he = "לומד ($count)"
)

fun Strings.vocabMasteredCount(count: Int): String = localized(
    ru = "Изучено ($count)",
    en = "Mastered ($count)",
    uk = "Вивчено ($count)",
    be = "Вывучана ($count)",
    pl = "Opanowane ($count)",
    cs = "Ovládnuté ($count)",
    he = "נלמד ($count)"
)

fun Strings.vocabAllBooksCount(count: Int): String = "$vocabAllBooks ($count)"

val Strings.thisBookLabel: String
    get() = localized(
        ru = "Эта книга",
        en = "This book",
        uk = "Ця книга",
        be = "Гэтая кніга",
        pl = "Ta książka",
        cs = "Tato kniha",
        he = "הספר הזה"
    )

val Strings.saveQuoteOrNotePlaceholder: String
    get() = localized(
        ru = "Сохранить цитату или заметку…",
        en = "Save a quote or note…",
        uk = "Зберегти цитату або нотатку…",
        be = "Захаваць цытату ці нататку…",
        pl = "Zapisz cytat lub notatkę…",
        cs = "Uložit citát nebo poznámku…",
        he = "שמירת ציטוט או הערה…"
    )

val Strings.shareImageButton: String
    get() = localized(
        ru = "Поделиться картинкой",
        en = "Share image",
        uk = "Поділитися картинкою",
        be = "Падзяліцца выявай",
        pl = "Udostępnij obraz",
        cs = "Sdílet obrázek",
        he = "שיתוף תמונה"
    )

// OPDS Catalog & Author Profile
val Strings.opdsLoadingMore: String
    get() = localized(
        ru = "Загружаем ещё…",
        en = "Loading more…",
        uk = "Завантажуємо ще…",
        be = "Загружаем яшчэ…",
        pl = "Wczytywanie…",
        cs = "Načítání…",
        he = "טוען עוד…"
    )

val Strings.opdsLoadMoreResults: String
    get() = localized(
        ru = "Загрузить ещё результаты",
        en = "Load more results",
        uk = "Завантажити ще результати",
        be = "Загрузіць яшчэ вынікі",
        pl = "Załaduj więcej wyników",
        cs = "Načíst další výsledky",
        he = "טען עוד תוצאות"
    )

val Strings.authorBioCollapse: String
    get() = localized(
        ru = "Свернуть",
        en = "Show less",
        uk = "Згорнути",
        be = "Згарнуць",
        pl = "Zwiń",
        cs = "Sbalit",
        he = "הצג פחות"
    )

val Strings.authorBioReadMore: String
    get() = localized(
        ru = "Читать полностью",
        en = "Read more",
        uk = "Читати повністю",
        be = "Чытаць цалкам",
        pl = "Czytaj całość",
        cs = "Číst více",
        he = "קרא עוד"
    )

fun Strings.authorBooksCountLabel(count: Int): String = when (this) {
    is RuStrings -> pluralRu(count, "книга", "книги", "книг")
    is UkStrings -> pluralRu(count, "книга", "книги", "книг")
    is BeStrings -> pluralRu(count, "кніга", "кнігі", "кніг")
    is PlStrings -> pluralPl(count, "książka", "książki", "książek")
    is CsStrings -> if (count == 1) "$count kniha" else if (count in 2..4) "$count knihy" else "$count knih"
    is HeStrings -> if (count == 1) "ספר אחד" else "$count ספרים"
    else -> if (count == 1) "1 book" else "$count books"
}

fun Strings.authorSeriesCountLabel(count: Int): String = when (this) {
    is RuStrings -> pluralRu(count, "серия", "серии", "серий")
    is UkStrings -> pluralRu(count, "серія", "серії", "серій")
    is BeStrings -> pluralRu(count, "серыя", "серыі", "серый")
    is PlStrings -> pluralPl(count, "seria", "serie", "serii")
    is CsStrings -> if (count == 1) "$count série" else if (count in 2..4) "$count série" else "$count sérií"
    is HeStrings -> if (count == 1) "סדרה אחת" else "$count סדרות"
    else -> if (count == 1) "1 series" else "$count series"
}

private fun pluralRu(count: Int, one: String, few: String, many: String): String {
    val mod100 = count % 100
    val mod10 = count % 10
    val word = when {
        mod100 in 11..14 -> many
        mod10 == 1 -> one
        mod10 in 2..4 -> few
        else -> many
    }
    return "$count $word"
}

private fun pluralPl(count: Int, one: String, few: String, many: String): String {
    val mod100 = count % 100
    val mod10 = count % 10
    val word = when {
        count == 1 -> one
        mod100 in 12..14 -> many
        mod10 in 2..4 -> few
        else -> many
    }
    return "$count $word"
}

// Characters sheet
val Strings.charactersSheetTitle: String
    get() = localized(
        ru = "Персонажи книги",
        en = "Characters",
        uk = "Персонажі книги",
        be = "Персанажы кнігі",
        pl = "Postacie",
        cs = "Postavy",
        he = "דמויות"
    )

val Strings.characterNewTitle: String
    get() = localized(
        ru = "Новый персонаж",
        en = "New character",
        uk = "Новий персонаж",
        be = "Новы персанаж",
        pl = "Nowa postać",
        cs = "Nová postava",
        he = "דמות חדשה"
    )

val Strings.characterEditTitle: String
    get() = localized(
        ru = "Редактировать персонажа",
        en = "Edit character",
        uk = "Редагувати персонажа",
        be = "Рэдагаваць персанажа",
        pl = "Edytuj postać",
        cs = "Upravit postavu",
        he = "עריכת דמות"
    )

val Strings.characterNameLabel: String
    get() = localized(ru = "Имя", en = "Name", uk = "Ім'я", be = "Імя", pl = "Imię", cs = "Jméno", he = "שם")

val Strings.characterRoleLabel: String
    get() = localized(
        ru = "Роль / кто это",
        en = "Role / description",
        uk = "Роль / хто це",
        be = "Роля / хто гэта",
        pl = "Rola / opis",
        cs = "Role / popis",
        he = "תפקיד / תיאור"
    )

val Strings.characterRolePlaceholder: String
    get() = localized(
        ru = "Напр. главный герой, наставник…",
        en = "E.g. protagonist, mentor…",
        uk = "Напр. головний герой, наставник…",
        be = "Напр. галоўны герой, настаўнік…",
        pl = "Np. główny bohater, mentor…",
        cs = "Např. hlavní hrdina, mentor…",
        he = "למשל גיבור ראשי, מנטור…"
    )

val Strings.characterNoteLabel: String
    get() = localized(
        ru = "Заметка",
        en = "Note",
        uk = "Нотатка",
        be = "Нататка",
        pl = "Notatka",
        cs = "Poznámka",
        he = "הערה"
    )

val Strings.characterNotePlaceholder: String
    get() = localized(
        ru = "Связи, детали сюжета, характер…",
        en = "Relationships, plot details, traits…",
        uk = "Зв'язки, деталі сюжету, характер…",
        be = "Сувязі, дэталі сюжэту, характар…",
        pl = "Relacje, szczegóły fabuły, cechy…",
        cs = "Vztahy, detaily děje, povaha…",
        he = "קשרים, פרטי עלילה, תכונות…"
    )

val Strings.characterAddManually: String
    get() = localized(
        ru = "Добавить вручную",
        en = "Add manually",
        uk = "Додати вручну",
        be = "Дадаць уручную",
        pl = "Dodaj ręcznie",
        cs = "Přidat ručně",
        he = "הוספה ידנית"
    )

val Strings.characterFindOnWikipedia: String
    get() = localized(
        ru = "Найти в Википедии",
        en = "Find on Wikipedia",
        uk = "Знайти у Вікіпедії",
        be = "Знайсці ў Вікіпедыі",
        pl = "Znajdź w Wikipedii",
        cs = "Najít na Wikipedii",
        he = "חיפוש בוויקיפדיה"
    )

val Strings.wikipediaShort: String
    get() = localized(
        ru = "Википедия",
        en = "Wikipedia",
        uk = "Вікіпедія",
        be = "Вікіпедыя",
        pl = "Wikipedia",
        cs = "Wikipedie",
        he = "ויקיפדיה"
    )

val Strings.manuallyShort: String
    get() = localized(
        ru = "Вручную",
        en = "Manually",
        uk = "Вручну",
        be = "Уручную",
        pl = "Ręcznie",
        cs = "Ručně",
        he = "ידנית"
    )

val Strings.characterAddAll: String
    get() = localized(
        ru = "Добавить всех",
        en = "Add all",
        uk = "Додати всіх",
        be = "Дадаць усіх",
        pl = "Dodaj wszystkich",
        cs = "Přidat všechny",
        he = "הוסף הכל"
    )

val Strings.characterAddContentDesc: String
    get() = localized(
        ru = "Добавить персонажа",
        en = "Add character",
        uk = "Додати персонажа",
        be = "Дадаць персанажа",
        pl = "Dodaj postać",
        cs = "Přidat postavu",
        he = "הוסף דמות"
    )

val Strings.charactersEmptyTitle: String
    get() = localized(
        ru = "Список персонажей пока пуст",
        en = "No characters yet",
        uk = "Список персонажів поки порожній",
        be = "Спіс персанажаў пакуль пусты",
        pl = "Lista postaci jest pusta",
        cs = "Seznam postav je zatím prázdný",
        he = "רשימת הדמויות ריקה"
    )

val Strings.charactersEmptySubtitle: String
    get() = localized(
        ru = "Найдите героев автоматически или добавьте вручную.",
        en = "Find characters automatically or add them manually.",
        uk = "Знайдіть героїв автоматично або додайте вручну.",
        be = "Знайдзіце герояў аўтаматычна або дадайце ўручную.",
        pl = "Wyszukaj postacie automatycznie lub dodaj ręcznie.",
        cs = "Vyhledejte postavy automaticky nebo je přidejte ručně.",
        he = "מצא דמויות אוטומטית או הוסף ידנית."
    )

fun Strings.charactersFoundCount(count: Int): String = localized(
    ru = "Найденные герои ($count)",
    en = "Found characters ($count)",
    uk = "Знайдені герої ($count)",
    be = "Знойдзеныя героі ($count)",
    pl = "Znalezione postacie ($count)",
    cs = "Nalezené postavy ($count)",
    he = "דמויות שנמצאו ($count)"
)

// Update channel descriptions
val Strings.updateChannelReleaseDesc: String
    get() = localized(
        ru = "Официальные стабильные сборки",
        en = "Official stable builds",
        uk = "Офіційні стабільні збірки",
        be = "Афіцыйныя стабільныя зборкі",
        pl = "Oficjalne stabilne wydania",
        cs = "Oficiální stabilní sestavení",
        he = "גרסאות יציבות רשמיות"
    )

val Strings.updateChannelBetaDesc: String
    get() = localized(
        ru = "Предварительные сборки с новыми функциями",
        en = "Preview builds with new features",
        uk = "Попередні збірки з новими функціями",
        be = "Папярэднія зборкі з новымі функцыямі",
        pl = "Wersje testowe z nowymi funkcjami",
        cs = "Předběžná sestavení s novými funkcemi",
        he = "גרסאות בטא עם תכונות חדשות"
    )
