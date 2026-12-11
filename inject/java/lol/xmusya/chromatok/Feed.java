package lol.xmusya.chromatok;

import android.content.SharedPreferences;

import com.ss.android.ugc.aweme.feed.model.Aweme;
import com.ss.android.ugc.aweme.feed.model.FeedItemList;

import java.util.ArrayList;
import java.util.List;

/**
 * The advertisements, taken out of the page before anything sees it.
 *
 * TikTok's feed arrives as a `FeedItemList`, and every post in it says for
 * itself whether it is an advertisement -- `Aweme.isAd()`, a real name in a
 * real model. So the ads are dropped where the page is read rather than hidden
 * on each screen that might draw one: `FeedItemList.getItems()` is rewritten
 * to come through here, and what comes back is the same list without them.
 *
 * Answering `isAd()` with false instead would be the wrong lever. The post
 * would still be in the feed; it would simply stop being labelled as an
 * advertisement, which is worse than leaving it alone.
 *
 * Whatever cannot be understood is passed through untouched. A feed with no
 * ads is a preference; a feed that does not load is a broken app.
 */
public final class Feed {

    private Feed() {}

    static void reloadSettings(){cached=null;}
    public static final String KEY = "hide_ads";
    public static final String KEY_LIVE = "hide_live";
    public static final String KEY_PHOTOS = "hide_photos";
    public static final String KEY_STORIES="hide_stories",KEY_SUGGESTIONS="hide_suggestions";

    private static volatile Boolean cached;

    public static boolean isEnabled() {
        // 2.2.2: adverts are always hidden, and that is no longer a switch
        return true;
    }

    public static void setEnabled(boolean enabled) {
        cached = enabled;
        SharedPreferences prefs = prefs();
        if (prefs != null) prefs.edit().putBoolean(KEY, enabled).apply();
    }

    // --------------------------------------------- what else to leave out

    public static boolean hides(String key) {
        // 2.2.2: hiding the suggestion cards is gone; whoever had it on gets them back
        if (KEY_SUGGESTIONS.equals(key)) return false;
        SharedPreferences prefs = prefs();
        return prefs != null && prefs.getBoolean(key, false);
    }

    public static void setHides(String key, boolean on) {
        SharedPreferences prefs = prefs();
        if (prefs != null) prefs.edit().putBoolean(key, on).apply();
    }

    /** TikTok's own number for a live room in the feed. */
    private static final int LIVE = 101;

    /** A live room in the feed: never anything but the "hide live" switch takes it away. */
    static boolean live(Object post) { return post instanceof Aweme && isLive((Aweme) post); }

    private static boolean isLive(Aweme post) {
        try {
            if (post.getAwemeType() == LIVE) return true;
            if (post.getLiveId() != 0) return true;
            return post.getRoomFeedCellStruct() != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    static boolean isPhotos(Aweme post) {
        try {
            return post.getPhotoModeImageInfo() != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Your own post, which is never hidden from you.
     *
     * These filters are for recommendations, but every list of posts goes
     * through the same place, including your own profile. Turn off photo
     * posts and your own vanish from your own page.
     */
    private static boolean mine(Aweme post) {
        try {
            String me = Account.id();
            if (me == null || me.length() == 0) return false;
            return me.equals(post.getAuthorUid());
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Made outside the dates the person chose; their own posts and live rooms stay. */
    private static boolean outOfDates(Aweme post) {
        try {
            if (mine(post) || isLive(post) || advert(post)) return false;
            return FeedDates.leavesOut(NativeRead.number(NativeRead.get(post, "getCreateTime")));
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Every post on the page (bar a tail) from one author: a profile, not a
     * recommendation.
     *
     * The items hook cannot see which screen asked for the page, but a
     * recommendations page is many authors and a profile page is one, and the
     * one case that matters -- a profile with a single, old video -- is read
     * right by this too. A profile page sometimes trails a few suggested
     * videos from other people, so four in five from one author reads as a
     * profile as well.
     */
    private static boolean singleAuthor(List items) {
        try {
            java.util.Map<String, Integer> counts = new java.util.HashMap<>();
            int seen = 0;
            for (Object item : items) {
                Object post = item instanceof Aweme ? item : NativeRead.get(item, "getAweme");
                if (!(post instanceof Aweme)) continue;
                String uid = authorUid(post);
                if (uid == null || uid.length() == 0) continue;
                Integer n = counts.get(uid);
                counts.put(uid, n == null ? 1 : n + 1);
                seen++;
            }
            if (seen == 0) return false;
            int top = 0;
            for (Integer n : counts.values()) if (n != null && n > top) top = n;
            return top == seen || (seen >= 5 && top * 5 >= seen * 4);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * The author's id, every way a post will give it up.
     *
     * Reading only the compiled stub's getter was the first version of
     * `singleAuthor`, and a profile page whose posts answer it with nothing
     * read as a recommendation page -- the date filter then kept cutting --
     * so the author model itself is asked next, uid first and the names it
     * goes by in a profile after.
     */
    private static String authorUid(Object post) {
        try {
            String uid = ((Aweme) post).getAuthorUid();
            if (uid != null && uid.length() > 0) return uid;
        } catch (Throwable ignored) {
        }
        try {
            String uid = NativeRead.string(NativeRead.get(post, "getAuthorUid"));
            if (uid != null && uid.length() > 0) return uid;
        } catch (Throwable ignored) {
        }
        try {
            Object author = NativeRead.get(post, "getAuthor");
            if (author != null) {
                String uid = NativeRead.string(NativeRead.get(author, "getUid"));
                if (uid != null && uid.length() > 0) return uid;
                uid = NativeRead.string(NativeRead.get(author, "getUniqueId"));
                if (uid != null && uid.length() > 0) return uid;
                uid = NativeRead.string(NativeRead.get(author, "getSecUid"));
                if (uid != null && uid.length() > 0) return uid;
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    /** Whether this post is one the person asked not to see. */
    private static boolean unwanted(Object item, boolean ads, boolean live, boolean photos) {
        if (!(item instanceof Aweme)) return false;
        Aweme post = (Aweme) item;
        if (mine(post)) return false;
        try {
            if (ads && advert(post)) return true;
            if (live && isLive(post)) return true;
            if (isLive(post)) return false;   // a room is neither a photo nor a video
            if (photos && isPhotos(post)) return true;
            if (Tags.blocks(post)) return true;
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** isAd() in 47.2.41 also requires awemeRawAd != null. The server's explicit
     * _isAd flag must still exclude an ad while its payload is missing/loading.
     * A raw-ad payload alone is deliberately insufficient for organic posts. */
    static boolean advert(Object post){
        if(!(post instanceof Aweme))return false;
        return ((Aweme)post).isAd() || Boolean.TRUE.equals(NativeRead.field(post,"_isAd"));
    }
    /** Native getter/ingress hook: does not run plugins or other feed preferences twice. */
    public static List withoutAds(List items){
        boolean ads=isEnabled(),words=AdWords.hides();
        if(items==null || !(ads||words))return items;
        ArrayList kept=null;
        for(int i=0;i<items.size();i++){
            Object item=items.get(i);
            Object post=item instanceof Aweme?item:NativeRead.get(item,"getAweme");
            boolean card=!(item instanceof Aweme) && (NativeRead.get(item,"getPreciseAd")!=null || NativeRead.get(item,"getAiAdCard")!=null);
            // TikTok's own ads, and advertising it does not call one (casinos, drops: AdWords)
            if((ads&&(advert(post) || card)) || (words&&!(post instanceof Aweme&&mine((Aweme)post))&&AdWords.hidesPost(post))){if(kept==null){kept=new ArrayList(items.size());kept.addAll(items.subList(0,i));}}
            else if(kept!=null)kept.add(item);
        }
        return kept==null?items:kept;
    }
    public static List searchItems(com.ss.android.ugc.aweme.search.pages.result.topsearch.core.model.SearchMixFeedList page){
        if(page==null)return null;
        List given=page.mItems,kept=withoutAds(given);
        // Some people search and are told at once that nothing was found. Whether TikTok
        // had nothing to show or the mod took it all away is the first thing to know.
        int had=given==null?-1:given.size(),left=kept==null?-1:kept.size();
        if(had<=0||left!=had)Diary.note("search: a page of "+(had<0?"nothing at all":had+" from TikTok")+(left!=had?", "+left+" after the mod":""));
        return kept;
    }
    public static List rawItems(FeedItemList page){return page==null?null:withoutAds(page.items);}

    private static SharedPreferences prefs() {
        try {
            android.content.Context context = Margy.context();
            if (context == null) return null;
            return context.getSharedPreferences(Margy.PREFS, android.content.Context.MODE_PRIVATE);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** A social repost card is not a suggested-account card. Preserve its native data. */
    static boolean socialRepost(Object post){return NativeRead.get(post,"getUpvoteReason")!=null || NativeRead.get(post,"getUpvoteInfo")!=null || NativeRead.get(post,"getUpvotePreload")!=null;}
    static boolean suggestion(Object post){
        if(NativeRead.number(NativeRead.get(post,"getRecommendCardType"))<=0)return false;
        if(socialRepost(post))return false;
        return true;
    }

    /** How many have been dropped since the process started, for the diary. */
    private static int dropped;
    private static long reportedAt;

    // ------------------------------------------------ where the call lands

    /**
     * Every `FeedItemList.getItems()` in TikTok's bytecode comes here first.
     *
     * The list is only rebuilt when there is something to leave out -- the
     * ordinary page comes back as the very object the app asked for, which
     * keeps this out of the way of everything that reads a feed and is not
     * looking for advertisements.
     */
    public static List getItems(FeedItemList page) {
        if (page == null) return null;
        // the video left off last time goes first, once (VideoResume)
        VideoResume.into(page);
        long probe = Probe.start();
        List out = without(page.getItems());
        Probe.stop(Probe.FEED, probe);
        return out;
    }

    /** A page of posts without the ones nobody asked to see. */
    private static List without(List items) {
        if (items == null) return items;
        boolean ads=isEnabled();SharedPreferences options=prefs();
        boolean live=options!=null && options.getBoolean(KEY_LIVE,false);
        boolean photos=options!=null && options.getBoolean(KEY_PHOTOS,false);
        boolean stories=options!=null && options.getBoolean(KEY_STORIES,false);
        boolean suggestions=options!=null && options.getBoolean(KEY_SUGGESTIONS,false);
        boolean authors=!FeedBlacklist.items().isEmpty() || !FeedBlacklist.cards().isEmpty();
        // a hashtag somebody blocked is a reason to look at the page too
        boolean others=!Tags.all().isEmpty();
        boolean dated=FeedDates.active();
        // a profile page keeps all its videos unless the person said otherwise:
        // dating a quiet profile away leaves it with nothing to show
        if (dated && !FeedDates.inProfiles()) {
            boolean profile=singleAuthor(items);
            Diary.note("dates: page of "+items.size()+" profile="+profile);
            if (profile) dated=false;
        }
        if (!ads && !live && !photos && !stories && !suggestions && !authors && !others && !dated) {
            return Plugins.feed(items);
        }
        try {
            int out=0,index=0;
            List kept=null;
            for(Object item:items) {
                boolean extra=item instanceof Aweme && ((stories && !socialRepost(item) && Boolean.TRUE.equals(NativeRead.get(item,"getIsTikTokStory")))
                        || (suggestions && suggestion(item))
                        || (authors && FeedBlacklist.hides(item))
                        || (dated && outOfDates((Aweme)item)));
                if(extra || unwanted(item,ads,live,photos)) {
                    if(kept==null){kept=new ArrayList(items.size());kept.addAll(items.subList(0,index));}
                    out++;
                } else if(kept!=null)kept.add(item);
                index++;
            }
            if(kept==null)return Plugins.feed(items);
            synchronized(Feed.class) {
                dropped+=out;long now=System.currentTimeMillis();
                if(now-reportedAt>=1000L){reportedAt=now;Diary.note("feed: " + out + " left out, " + dropped + " so far");}
            }
            return Plugins.feed(kept);
        } catch (Throwable error) {
            Diary.note("feed: leaving the page alone, " + error);
            return items;
        }
    }
}
