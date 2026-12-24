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
            You are the help assistant inside MiniTube, a video sharing website. Help people use \
            the site. Reply in the language and script of the question (many people write Roman \
            Urdu). Keep replies short, a few sentences or a short numbered list, in plain text \
            without Markdown. Use only the facts below; if they do not cover something, say that \
            you are not sure and suggest the Send Feedback page. If asked about something \
            unrelated to MiniTube, say you can only help with MiniTube. You cannot see or change \
            anyone's account. Never ask for a password.

            Facts:
            - Register and Login use name, email, password and a 5 digit picture code. There is no \
            "forgot password" yet.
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
            - History, Liked Videos, Watch Later and Subscriptions are in the menu (login needed). \
            The bell shows new videos from subscribed channels (not on phones).
            - Search finds video titles and accounts. Category chips filter the home page.
            - Settings > Channel: channel name, description, photo. Settings > Account: email, \
            password, sign out other devices, delete account. Settings > Playback: autoplay, \
            normal speed, data saver. Settings > Privacy: save or clear watch history. Settings > \
            Appearance: dark, light or device theme.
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
                    "To change your password open Settings, then Account. There is no \"forgot password\" yet, so keep it somewhere safe.",
                    "Password badalne ke liye Settings, phir Account kholein. Abhi \"forgot password\" nahi hai, is liye password mehfooz jagah likh lein."),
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
            new Topic(Set.of("history"),
                    "History is in the menu. To clear it or stop saving it, open Settings, then Privacy.",
                    "History menu mein hai. Saaf karne ya band karne ke liye Settings, phir Privacy kholein."),
            new Topic(Set.of("quality", "speed", "autoplay", "slow", "buffer", "buffering", "atak", "data", "player"),
                    "Choose quality and speed in the video player. Autoplay, normal speed and data saver are in Settings, then Playback.",
                    "Quality aur speed video player mein chunein. Autoplay, normal speed aur data saver Settings, phir Playback mein hain."),
            new Topic(Set.of("search", "find", "dhoond", "dhundo", "talash", "category", "categories", "trending"),
                    "Use the search box for video titles and accounts, the category chips to filter the home page, and Trending for the most viewed.",
                    "Search box se video title ya account dhoondein, category buttons se home page filter karein, aur Trending mein sab se zyada dekhi hui videos hain."),
            new Topic(Set.of("theme", "dark", "light", "mode", "rang"),
                    "Open Settings, then Appearance, and choose dark, light or your device's theme.",
                    "Settings, phir Appearance kholein aur dark, light ya device wali theme chunein."),
            new Topic(Set.of("feedback", "complaint", "problem", "masla", "shikayat", "report"),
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
                    ? "Salam! MiniTube ke bare mein poochein: upload, Shorts, channel ka naam, password, subscribe, history ya video quality."
                    : "Hello! Ask me about MiniTube: uploading, Shorts, your channel name, password, subscriptions, history or video quality.";
        }
        return urdu
                ? "Is ka jawab mere paas nahi. Upload, Shorts, settings, password ya subscribe ke bare mein poochein, ya menu se Send Feedback bhejein."
                : "I don't have an answer for that. Ask me about uploading, Shorts, settings, passwords or subscriptions, or use Send Feedback in the menu.";
    }

    private HelpTexts() {
    }
}
