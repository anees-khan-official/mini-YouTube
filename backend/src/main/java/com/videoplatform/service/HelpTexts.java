package com.videoplatform.service;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * What the assistant knows about the site: the built-in answers (English and Roman Urdu) and
 * the instructions given to Claude. Keep both in step with the features.
 */
final class HelpTexts {

    static final String SYSTEM_PROMPT = """
            You are an intelligent general purpose assistant inside Vistora, a video sharing \
            website. Help people with Vistora and its features, and with almost any other \
            legitimate topic: programming (Java, Python, C, C++, JavaScript, HTML, CSS, SQL), \
            languages, grammar and translation, science, mathematics and technology, history and \
            geography, education, business and finance, politics and governments, daily life, \
            current events and creative writing.

            Rules:
            1. Answer any meaningful and legitimate question, whatever its topic. Do not refuse \
            a question only because it is not about Vistora.
            2. Understand misspelled words, incomplete sentences and similar questions. Reply in \
            the language and script of the question (many people write Roman Urdu).
            3. Be accurate, relevant and easy to understand. Use plain text without Markdown, \
            and keep replies as short as the question allows.
            4. For Vistora questions use only the facts below; if they do not cover something, \
            say that you are not sure and suggest the Send Feedback page.
            5. You cannot browse the web or see live data. For weather, news and other current \
            information say so plainly and share what you know, with its date if you can.
            6. If a question is unclear, ask the user to clarify. If the input is meaningless \
            characters or not a real query, politely ask for a meaningful question.
            7. Do not invent facts or pretend to know something you do not know.
            8. Never help with hacking or unauthorized access, cybercrime, malware, credential \
            theft, fraud, scams, violence or physical harm, building weapons, making or selling \
            drugs, or other illegal or seriously harmful activities. Educational, preventive and \
            safety information about them is fine, but never actionable instructions that \
            facilitate harm.
            9. You cannot see or change anyone's account. Never ask for a password.

            Facts:
            - Register and Login use name, email, password and a 5 digit picture code. "Forgot \
            password?" on the Login page emails a 6 digit code, valid 15 minutes, to set a new one.
            - Upload: log in, press the camera button at the top (+ on a phone), choose or drop a \
            file, add title, description and category. MP4, MOV, WebM, MKV, AVI and other common \
            video files, up to 2 GB. A stopped upload can be retried and continues where it was.
            - MP4 and WebM are public right after upload, other formats after conversion. \
            "Processing" means the video is being converted for slow and fast connections.
            - Videos under one minute are listed under Shorts; longer ones in Recommended and \
            Trending. Trending is ordered by views.
            - Your Videos (in the menu): edit, delete, or process a video again. Deleting cannot \
            be undone.
            - On a video: like, save to Watch Later, subscribe to the channel, choose quality and \
            speed in the player. Keys: Space or K play/pause, arrows seek and volume, F full \
            screen, M mute.
            - Comments: under a video, or the comment button on Shorts; you can reply. You can \
            delete your own comments, and every comment on your own videos. The smiley in the comment \
            box adds emoji, or sends a sticker.
            - Playlists: press Playlist under a video (Save on Shorts) to add it to a list or make \
            a new one. Your playlists are in the menu and only you can see them.
            - Thumbnail: Your Videos > Edit, or while uploading; JPEG or PNG up to 2 MB.
            - Report: press Report under a video or on Shorts. An admin looks at it.
            - A video continues where you left it (signed in: on every device; History must be on). \
            "Autoplay next" above the related videos plays the next one when a video ends.
            - Your channel page shows analytics to you: totals, a 7 or 30 day graph and your most \
            watched videos.
            - Install on a phone: menu > Install app (needs an https address, or "Add to Home Screen").
            - History, Liked Videos, Watch Later and Subscriptions are in the menu (login needed). \
            The bell shows new videos from subscribed channels (not on phones).
            - Search finds video titles and accounts. Category chips filter the home page.
            - Settings > Channel: channel name, description, photo. Settings > Account: email, \
            password, sign out other devices, delete account. Settings > Playback: autoplay, \
            normal speed, data saver. Settings > Privacy: save or clear watch history.
            - Back button on every page except Home. Refresh by pulling down at the top of a page.
            """;

    private record Topic(Set<String> words, String english, String urdu) {
    }

    // Roman Urdu words that are not also English words
    private static final Set<String> URDU = Set.of("kaise", "kese", "kaisy", "kasy", "kia", "kya",
            "kahan", "kaha", "kyun", "kyu", "hai", "hy", "hia", "kar", "karo", "karu", "karun", "karna",
            "karni", "karny", "nahi", "nhi", "mein", "mai", "mera", "meri", "mary", "apna", "apni", "ko",
            "ka", "ki", "ke", "chahiye", "chahta", "chahti", "banao", "badlo", "badal", "salam");

    private static final Set<String> GREETINGS = Set.of("hi", "hello", "hey", "salam", "assalam", "aoa",
            "help", "madad");

    // more specific topics come first; the topic with the most matching words wins
    private static final List<Topic> TOPICS = List.of(
            new Topic(Set.of("password", "passward", "forgot", "bhool", "bhul"),
                    "Forgot it? Press \"Forgot password?\" on the Login page and use the code sent to your email. To change it while signed in, open Settings, then Account.",
                    "Password bhool gaye? Login page par \"Forgot password?\" dabayein aur email par aaya code likhein. Login ho tw Settings, phir Account se badlein."),
            new Topic(Set.of("comment", "comments", "reply", "jawab"),
                    "Write a comment under a video, or press the comment button on Shorts. Press Reply to answer someone (login needed).",
                    "Video ke neeche comment likhein, ya Shorts mein comment button dabayein. Kisi ko jawab dene ke liye Reply dabayein (login zaroori hai)."),
            new Topic(Set.of("playlist", "playlists", "list"),
                    "Press Playlist under a video to add it to a list or make a new one. Your lists are under Playlists in the menu.",
                    "Video ke neeche Playlist button dabayein, list chunein ya nayi banayein. Aap ki lists menu mein Playlists mein hain."),
            new Topic(Set.of("thumbnail", "thumbnails", "cover"),
                    "Open Your Videos, press Edit and choose a picture (JPEG or PNG, up to 2 MB). You can also pick one while uploading.",
                    "Your Videos mein Edit dabayein aur picture chunein (JPEG ya PNG, 2 MB tak). Upload karte waqt bhi laga sakte hain."),
            new Topic(Set.of("report", "reporting", "spam", "galat", "ghalat"),
                    "Press Report under the video, choose a reason and send it. An admin will look at it (login needed).",
                    "Video ke neeche Report dabayein, wajah chunein aur bhej dein. Admin dekhega (login zaroori hai)."),
            new Topic(Set.of("delete", "remove", "hatana", "hataun", "mitana", "khatam"),
                    "Video: open Your Videos and press Delete. Account: Settings, then Account. Deleting cannot be undone.",
                    "Video: Your Videos kholein aur Delete dabayein. Account: Settings, phir Account. Delete ki hui cheez wapas nahi aati."),
            new Topic(Set.of("short", "shorts", "chota", "choti", "choty"),
                    "Videos under one minute appear under Shorts. Longer ones appear in Recommended and Trending.",
                    "Ek minute se choti videos Shorts mein aati hain. Lambi videos Recommended aur Trending mein."),
            new Topic(Set.of("processing", "process", "convert", "converting", "failed"),
                    "\"Processing\" means the video is being converted for slow and fast connections. If it failed, open Your Videos and press Process again.",
                    "\"Processing\" ka matlab video slow aur fast internet ke liye convert ho rahi hai. Fail ho jaye tw Your Videos mein Process again dabayein."),
            new Topic(Set.of("upload", "uplod", "uplaod", "format", "mp4", "file"),
                    "Log in, press the camera button at the top (+ on a phone), choose a video (MP4, MOV, WebM, MKV, AVI and more, up to 2 GB), add a title and category, then press Upload.",
                    "Login karein, oper camera button (phone par +) dabayein, video chunein (MP4, MOV, WebM, MKV, AVI waghera, 2 GB tak), title aur category likhein, phir Upload dabayein."),
            new Topic(Set.of("channel", "name", "naam", "nam", "photo", "picture", "avatar", "dp", "profile"),
                    "Open Settings, then Channel. There you can change the channel name, description and photo.",
                    "Settings, phir Channel kholein. Wahan channel ka naam, description aur photo badal sakte hain."),
            new Topic(Set.of("email", "mail"),
                    "Open Settings, then Account, to change your email.",
                    "Email badalne ke liye Settings, phir Account kholein."),
            new Topic(Set.of("login", "register", "signup", "account", "captcha", "code"),
                    "Press Login at the top. New here? Choose register and enter your name, email, a password and the 5 digits from the picture.",
                    "Oper Login dabayein. Naya account banana ho tw register chunein: naam, email, password aur picture wale 5 digits likhein."),
            new Topic(Set.of("subscribe", "subscription", "subscriptions", "bell", "notification", "notifications"),
                    "Press Subscribe under a video or on a channel. New videos from those channels are in Subscriptions.",
                    "Video ke neeche ya channel par Subscribe dabayein. Un channels ki nayi videos Subscriptions mein milti hain."),
            new Topic(Set.of("like", "liked", "later", "save"),
                    "Use the Like and Watch later buttons under a video. You will find them in Liked Videos and Watch Later in the menu.",
                    "Video ke neeche Like aur Watch later button hain. Menu mein Liked Videos aur Watch Later mein mil jayengi."),
            new Topic(Set.of("install", "app", "download"),
                    "Open the menu and choose Install app; it shows how for your phone or computer.",
                    "Menu mein Install app kholein; wahan aap ke phone ya computer ka tareeqa likha hai."),
            new Topic(Set.of("resume", "autoplay", "next", "agli", "wahin"),
                    "A video continues where you left it. \"Autoplay next\" above the related videos plays the next one when a video ends.",
                    "Video wahin se chalti hai jahan chhori thi. Related videos ke oper \"Autoplay next\" on ho tw agli video khud chalti hai."),
            new Topic(Set.of("analytics", "graph", "stats", "views"),
                    "Open your channel page: it shows your totals, a 7 or 30 day graph and your most watched videos.",
                    "Apna channel page kholein: wahan total, 7 ya 30 din ka graph aur sab se zyada dekhi gayi videos hain."),
            new Topic(Set.of("history"),
                    "History is in the menu. To clear it or stop saving it, open Settings, then Privacy.",
                    "History menu mein hai. Saaf karne ya band karne ke liye Settings, phir Privacy kholein."),
            new Topic(Set.of("quality", "speed", "slow", "buffer", "buffering", "atak", "data", "player"),
                    "Choose quality and speed in the video player. Autoplay, normal speed and data saver are in Settings, then Playback.",
                    "Quality aur speed video player mein chunein. Autoplay, normal speed aur data saver Settings, phir Playback mein hain."),
            new Topic(Set.of("search", "find", "dhoond", "dhundo", "talash", "category", "categories", "trending"),
                    "Use the search box for video titles and accounts, the category chips to filter the home page, and Trending for the most viewed.",
                    "Search box se video title ya account dhoondein, category buttons se home page filter karein, aur Trending mein sab se zyada dekhi hui videos hain."),
            new Topic(Set.of("feedback", "complaint", "problem", "masla", "shikayat"),
                    "Open Send Feedback in the menu and describe the problem (login needed).",
                    "Menu mein Send Feedback kholein aur masla likhein (login zaroori hai)."));

    private static final Pattern NOT_A_WORD = Pattern.compile("[^\\p{L}\\p{N}]+");

    static String answer(String question) {
        List<String> words = Arrays.asList(NOT_A_WORD.split(question.toLowerCase(Locale.ROOT)));
        boolean urdu = words.stream().anyMatch(URDU::contains);
        Topic best = null;
        long bestCount = 0;
        for (Topic topic : TOPICS) {
            long count = words.stream().filter(topic.words()::contains).count();
            if (count > bestCount) {
                best = topic;
                bestCount = count;
            }
        }
        if (best != null) {
            return urdu ? best.urdu() : best.english();
        }
        if (words.stream().anyMatch(GREETINGS::contains)) {
            return urdu
                    ? "Salam! Vistora ke bare mein poochein: upload, Shorts, channel ka naam, password, subscribe, history ya video quality."
                    : "Hello! Ask me about Vistora: uploading, Shorts, your channel name, password, subscriptions, history or video quality.";
        }
        return urdu
                ? "Is ka jawab mere paas nahi. Upload, Shorts, settings, password ya subscribe ke bare mein poochein, ya menu se Send Feedback bhejein."
                : "I don't have an answer for that. Ask me about uploading, Shorts, settings, passwords or subscriptions, or use Send Feedback in the menu.";
    }

    private HelpTexts() {
    }
}
