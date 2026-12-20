package com.aura.reader.data.repository

import com.aura.reader.data.model.BlockType
import com.aura.reader.data.model.Book
import com.aura.reader.data.model.BookFormat
import com.aura.reader.data.model.Chapter
import com.aura.reader.data.model.FormattedBlock
import com.aura.reader.data.model.withComputedVolume
import com.aura.reader.ui.theme.AppLanguage

internal object SampleBookProvider {

    const val SAMPLE_BOOK_ID = "sample_book"
    const val SAMPLE_BOOK_URI = "sample://local"
    const val LEGACY_SAMPLE_URI = "sample://aura_guide"

    fun isSampleBook(book: Book): Boolean =
        book.id == SAMPLE_BOOK_ID ||
            book.uriString == SAMPLE_BOOK_URI ||
            book.uriString == LEGACY_SAMPLE_URI

    fun build(language: AppLanguage = AppLanguage.RU): Book {
        return when (language) {
            AppLanguage.RU, AppLanguage.UK, AppLanguage.BE -> buildRussian()
            else -> buildEnglish()
        }
    }

    private fun chapter(
        id: String,
        title: String,
        order: Int,
        blocks: List<FormattedBlock>
    ): Chapter {
        val plain = blocks
            .filter { it.type != BlockType.IMAGE && it.type != BlockType.DIVIDER }
            .joinToString("\n\n") { block ->
                if (block.subText.isNullOrBlank()) block.text
                else "${block.text}\n— ${block.subText}"
            }
        return Chapter(
            id = id,
            title = title,
            content = plain,
            blocks = blocks,
            order = order
        )
    }

    private fun buildRussian(): Book {
        val chapters = listOf(
            chapter(
                id = "ch_1",
                title = "Глава 1. Добро пожаловать в Aura Reader",
                order = 0,
                blocks = listOf(
                    FormattedBlock(
                        type = BlockType.TITLE,
                        text = "Глава 1. Добро пожаловать в Aura Reader"
                    ),
                    FormattedBlock(
                        type = BlockType.EPIGRAPH,
                        text = "«Хорошая книга — это не просто текст, а место, куда приятно возвращаться».",
                        subText = "Команда Aura Reader"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Это короткая интерактивная книга-гид. На ней удобно сразу проверить, как выглядят абзацы, эпиграфы, стихи, сноски [1] и выделение текста."
                    ),
                    FormattedBlock(
                        type = BlockType.SUBTITLE,
                        text = "Два стиля интерфейса"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "В настройках можно переключаться между Liquid Glass с полупрозрачным стеклом и мягкой оптикой и классическим Material 3 Expressive с динамическими цветами Material You. Для электронных чернил предусмотрен отдельный режим E-Ink без лишних анимаций."
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Оформление читалки живёт отдельно от остального приложения: доступны светлая, тёмная, сепия и AMOLED-темы, а также свои цветовые пресеты и сезонное оформление интерфейса."
                    )
                )
            ),
            chapter(
                id = "ch_2",
                title = "Глава 2. Форматы и онлайн-каталог",
                order = 1,
                blocks = listOf(
                    FormattedBlock(
                        type = BlockType.TITLE,
                        text = "Глава 2. Форматы и онлайн-каталог"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Aura Reader открывает FB2, FB2.ZIP, EPUB, PDF, TXT, MOBI, AZW3 и CBZ. Файлы можно добавить кнопкой «+» на главном экране или открыть напрямую из файлового менеджера, мессенджера и браузера."
                    ),
                    FormattedBlock(
                        type = BlockType.SUBTITLE,
                        text = "Каталог прямо в приложении"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Во вкладке «Каталог» работает поиск по книгам, сериям и авторам через OPDS — с поддержкой зеркал и пользовательских каталогов. При открытии автора из Флибусты подгружается его профиль с фотографией, годами жизни, жанрами и биографией."
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Если у скачанной или локальной книги не хватает обложки или описания, их можно догрузить автоматически — прямо в карточке книги или массово в настройках."
                    )
                )
            ),
            chapter(
                id = "ch_3",
                title = "Глава 3. Перелистывание и шрифты",
                order = 2,
                blocks = listOf(
                    FormattedBlock(
                        type = BlockType.TITLE,
                        text = "Глава 3. Перелистывание и шрифты"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Коснитесь центра экрана, чтобы показать или скрыть панели управления. Нажатия по левому и правому краю листают страницы, а в нижней панели ждут оглавление, поиск по книге, настройки текста и ползунок прогресса."
                    ),
                    FormattedBlock(
                        type = BlockType.SUBTITLE,
                        text = "Режимы чтения и бумага"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Доступны три режима: непрерывная прокрутка, постраничное листание и объёмный Paper Curl с тактильным откликом перелистывания [2]. Попробуйте сменить режим в настройках читалки прямо сейчас."
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Кроме встроенных гарнитур можно подключить любые свои файлы .ttf и .otf. Размер шрифта, межстрочный интервал, поля, отступы, выравнивание и Bionic-чтение настраиваются под себя."
                    )
                )
            ),
            chapter(
                id = "ch_4",
                title = "Глава 4. Выделение, словарь и цитаты",
                order = 3,
                blocks = listOf(
                    FormattedBlock(
                        type = BlockType.TITLE,
                        text = "Глава 4. Выделение, словарь и цитаты"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Удерживайте палец на любом слове, чтобы вызвать меню действий: копирование, сохранение цитаты, словарь, перевод или чтение вслух с этого места. Попробуйте выделить слово палимпсест."
                    ),
                    FormattedBlock(
                        type = BlockType.SUBTITLE,
                        text = "Словарик и карточки"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Сохранённые слова попадают в общий словарь с карточками для повторения и переходом обратно к нужному месту в книге. А выделенные фрагменты можно превратить в аккуратную карточку-цитату и отправить друзьям."
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Для длинных романов и циклов пригодится справочник персонажей: отмечайте героев, их роли и связи, чтобы не путаться после перерыва."
                    )
                )
            ),
            chapter(
                id = "ch_5",
                title = "Глава 5. Озвучка и статистика",
                order = 4,
                blocks = listOf(
                    FormattedBlock(
                        type = BlockType.TITLE,
                        text = "Глава 5. Озвучка и статистика"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Нажмите на значок наушников, чтобы включить озвучку книги (TTS). Читалка работает в фоне, показывает управление в уведомлении, умеет менять скорость на лету и подсвечивает произносимое слово в тексте."
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Если любите засыпать под книги, поставьте таймер сна прямо в панели плеера — озвучка сама мягко остановится."
                    ),
                    FormattedBlock(
                        type = BlockType.SUBTITLE,
                        text = "Привычка читать"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Приложение считает реальную скорость чтения, оценивает время до конца книги и рисует тепловую карту активности по дням. Если статистика не нужна, её можно отключить."
                    )
                )
            ),
            chapter(
                id = "ch_6",
                title = "Глава 6. Библиотека и бэкапы",
                order = 5,
                blocks = listOf(
                    FormattedBlock(
                        type = BlockType.TITLE,
                        text = "Глава 6. Библиотека и бэкапы"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "В библиотеке работают полки «Читаю», «Непрочитанные», «Прочитанные», пользовательские коллекции, серии и избранное. Случайно удалённая книга попадает в корзину с возможностью отмены и восстановления."
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Личную подборку можно скрыть в защищённую папку под паролем, а всю библиотеку вместе с прогрессом, цитатами и настройками — выгрузить в архив бэкапа или отправить на Google Диск [3]."
                    ),
                    FormattedBlock(
                        type = BlockType.DIVIDER,
                        text = "* * *"
                    ),
                    FormattedBlock(
                        type = BlockType.VERSE,
                        text = "Страница шелестит в тиши,\nМеняя свет и шрифт под вечер.\nЛистай, запоминай, дыши —\nПусть каждая глава согреет."
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Приятного чтения!"
                    )
                )
            )
        )

        val footnotes = mapOf(
            "1" to "Сноска сработала! Так открываются примечания и комментарии в книгах FB2 и EPUB — без потери места в тексте.",
            "2" to "В режиме Paper Curl страница сгибается вслед за пальцем, а виброотклик имитирует шорох и лёгкое приземление бумаги (на устройствах с линейным вибромотором).",
            "3" to "Архив бэкапа можно сохранить локально или сразу отправить на Google Диск и восстановить на другом устройстве вместе с прогрессом, цитатами и настройками."
        )

        return Book(
            id = SAMPLE_BOOK_ID,
            title = "Гид по Aura Reader",
            author = "Aura Reader",
            format = BookFormat.FB2,
            uriString = SAMPLE_BOOK_URI,
            description = "Короткая интерактивная книга со всеми возможностями Aura Reader: форматами, режимами чтения, сносками, словарём, озвучкой и бэкапами.",
            genres = listOf("Справочник", "Демо"),
            chapters = chapters,
            footnotes = footnotes
        ).withComputedVolume()
    }

    private fun buildEnglish(): Book {
        val chapters = listOf(
            chapter(
                id = "ch_1",
                title = "Chapter 1. Welcome to Aura Reader",
                order = 0,
                blocks = listOf(
                    FormattedBlock(
                        type = BlockType.TITLE,
                        text = "Chapter 1. Welcome to Aura Reader"
                    ),
                    FormattedBlock(
                        type = BlockType.EPIGRAPH,
                        text = "“A good book isn’t just text — it’s a place you enjoy returning to.”",
                        subText = "Aura Reader Team"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "This short interactive guide lets you try paragraphs, epigraphs, verse, clickable footnotes [1], and text selection right away."
                    ),
                    FormattedBlock(
                        type = BlockType.SUBTITLE,
                        text = "Two Design Styles"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Switch between Liquid Glass with translucent surfaces and optical refraction, and classic Material 3 Expressive with Material You dynamic colors. There is also a dedicated E-Ink mode without heavy animations."
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "The reader uses its own theme independent of the library: choose Light, Dark, Sepia, or AMOLED, along with color presets and seasonal accents."
                    )
                )
            ),
            chapter(
                id = "ch_2",
                title = "Chapter 2. Formats & Catalog",
                order = 1,
                blocks = listOf(
                    FormattedBlock(
                        type = BlockType.TITLE,
                        text = "Chapter 2. Formats & Catalog"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Aura Reader supports FB2, FB2.ZIP, EPUB, PDF, TXT, MOBI, AZW3, and CBZ. Add files with the “+” button on the home screen or open them straight from your file manager, messenger, or browser."
                    ),
                    FormattedBlock(
                        type = BlockType.SUBTITLE,
                        text = "Built-in OPDS Catalog"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Search books, series, and authors in the Catalog tab with mirror and custom OPDS support. Opening a Flibusta author loads their profile with portrait photo, life dates, genres, and biography."
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Missing covers and descriptions for local books can be fetched automatically from the book card or in bulk from Settings."
                    )
                )
            ),
            chapter(
                id = "ch_3",
                title = "Chapter 3. Page Turns & Typography",
                order = 2,
                blocks = listOf(
                    FormattedBlock(
                        type = BlockType.TITLE,
                        text = "Chapter 3. Page Turns & Typography"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Tap the center of the screen to toggle the reader bars. Left and right edge taps flip pages, while the bottom bar holds the table of contents, in-book search, typography settings, and progress slider."
                    ),
                    FormattedBlock(
                        type = BlockType.SUBTITLE,
                        text = "Reading Modes & Custom Fonts"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Choose Continuous Scroll, Paged, or realistic Paper Curl with tactile page-flip haptics [2]. You can also import your own .ttf and .otf font files and tune size, line spacing, margins, alignment, and Bionic reading."
                    )
                )
            ),
            chapter(
                id = "ch_4",
                title = "Chapter 4. Selection, Dictionary & Quotes",
                order = 3,
                blocks = listOf(
                    FormattedBlock(
                        type = BlockType.TITLE,
                        text = "Chapter 4. Selection, Dictionary & Quotes"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Press and hold any word to copy, save a quote, look it up in the dictionary, translate it, or start reading aloud from there. Try selecting the word palimpsest."
                    ),
                    FormattedBlock(
                        type = BlockType.SUBTITLE,
                        text = "Vocabulary & Quote Cards"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Saved words go into your global Vocabulary with review flashcards and quick jumps back to the exact line in the book. Highlighted quotes can be shared as styled quote cards."
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "For long novels and series, the Characters directory helps you keep track of names, roles, and relationships."
                    )
                )
            ),
            chapter(
                id = "ch_5",
                title = "Chapter 5. Read Aloud (TTS) & Stats",
                order = 4,
                blocks = listOf(
                    FormattedBlock(
                        type = BlockType.TITLE,
                        text = "Chapter 5. Read Aloud (TTS) & Stats"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Tap the headphones icon to listen with text-to-speech. Playback keeps running in the background with media notification controls, live speed adjustment, and frame-synced word highlighting."
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Set a sleep timer right inside the audio sheet if you like falling asleep to books. Reading activity, speed estimates, and the daily heatmap are tracked on the Stats screen."
                    )
                )
            ),
            chapter(
                id = "ch_6",
                title = "Chapter 6. Library & Backups",
                order = 5,
                blocks = listOf(
                    FormattedBlock(
                        type = BlockType.TITLE,
                        text = "Chapter 6. Library & Backups"
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Organize books with Reading, Unread, and Finished shelves, custom collections, series, and favorites. Deleted books move to Trash with Undo and restore."
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Hide private books behind a password-protected folder, and export or restore your whole library, progress, quotes, and settings via ZIP backups or Google Drive [3]."
                    ),
                    FormattedBlock(
                        type = BlockType.DIVIDER,
                        text = "* * *"
                    ),
                    FormattedBlock(
                        type = BlockType.VERSE,
                        text = "Quiet pages turn beneath your hand,\nSoft light shifting as the evening slows.\nKeep the lines you want to understand,\nRead at ease wherever each chapter goes."
                    ),
                    FormattedBlock(
                        type = BlockType.PARAGRAPH,
                        text = "Happy reading!"
                    )
                )
            )
        )

        val footnotes = mapOf(
            "1" to "Footnote works! Notes and annotations from FB2 and EPUB books open right here without losing your place.",
            "2" to "In Paper Curl mode, the page bends under your finger and gentle haptics mimic paper rustling and landing (on devices with a linear actuator).",
            "3" to "Backups can be saved locally or sent straight to Google Drive, and restored on another device along with your progress, quotes, and settings."
        )

        return Book(
            id = SAMPLE_BOOK_ID,
            title = "Aura Reader Guide",
            author = "Aura Reader",
            format = BookFormat.FB2,
            uriString = SAMPLE_BOOK_URI,
            description = "A short interactive guide showcasing Aura Reader’s formats, reading modes, footnotes, dictionary, TTS, and backups.",
            genres = listOf("Guide", "Demo"),
            chapters = chapters,
            footnotes = footnotes
        ).withComputedVolume()
    }
}
