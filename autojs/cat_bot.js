"auto";
/**
 * cat_bot.js — AutoJS6 WhatsApp "!cat" bot.
 *
 * Listens for the module's incoming-message broadcast and replies with a
 * CatAAS image (https://cataas.com) to the same chat, quoting the message.
 *
 * Syntax:
 *   !cat                          random cat
 *   !cat #tag1,tag2               random cat with tags
 *   !cat #tag1,tag2 some text     tagged cat saying "some text"
 *   !cat some text                random cat saying "some text"
 *
 * Extra commands (composable, slash-prefixed so they never collide with text):
 *   !cat /tags [prefix]           list tags (optionally filtered by prefix)
 *   !cat /count                   how many cats are available
 *   !cat /id/<id> [text]          cat by id, optionally saying text
 *   !cat /avatar/<seed>           stable avatar for a seed
 *   !cat /placeholder/<WxH>       placeholder image, e.g. 600x400
 *   !cat /help                    this help
 *
 * Setup:
 *   1. In the module's Auto-send screen, enable "Broadcast messages" and add
 *      this line to the handlers (package only, no receiver class):
 *          org.autojs.autojs6
 *   2. Add AutoJS6's package to the module's allowed bridge packages.
 *   3. Run this script in AutoJS6 and keep it running.
 *
 * The whole script is wrapped in an IIFE so its top-level names cannot clash
 * with AutoJS6 globals.
 */

(function () {
    // -----------------------------------------------------------------------
    // config
    // -----------------------------------------------------------------------

    const CONFIG = {
        // Exact contact/chat names allowed to use the bot. Empty = allow all.
        whitelist: [],

        trigger: "!cat",
        baseUrl: "https://cataas.com",

        keepImages: false,        // true = leave the downloaded cat in the gallery
        deleteAfterMs: 120000,    // delete the MediaStore row after this delay
        rateRetries: 2,           // retries when the provider says "rate limited"
        rateRetryMs: 5000,
        maxTags: 80,              // /tags output cap
        timeoutMs: 40000
    };

    const ACTION = "ari.wap.MESSAGE";
    const EXTRA_JSON = "ari.wap.JSON";
    const PROVIDER = "content://ari.wap.bridge";

    // -----------------------------------------------------------------------
    // duplicate guard
    // -----------------------------------------------------------------------

    const seen = {};
    let seenCount = 0;

    function remember(id) {
        if (!id) return true;
        if (seen[id]) return false;
        seen[id] = true;
        if (++seenCount > 200) {
            const keys = Object.keys(seen);
            for (let i = 0; i < 100; i++) delete seen[keys[i]];
            seenCount -= 100;
        }
        return true;
    }

    function logErr(where, e) {
        console.error("cat_bot: " + where + ": " + (e && e.message ? e.message : e));
    }

    function allowed(name) {
        if (CONFIG.whitelist.length === 0) return true;
        return CONFIG.whitelist.indexOf(name) >= 0;
    }

    // -----------------------------------------------------------------------
    // command parsing
    // -----------------------------------------------------------------------

    // "!cat" or "!cat ..." (case-insensitive), returns the body or null
    function triggerBody(text) {
        const t = String(text || "").trim();
        const re = new RegExp("^" + CONFIG.trigger.replace(/[.*+?^${}()|[\]\\]/g, "\\$&")
            + "(?:\\s+([\\s\\S]*))?$", "i");
        const m = re.exec(t);
        return m ? (m[1] || "") : null;
    }

    // tags are leading #tokens; everything from the first non-# token is text
    function parseTagsAndText(body) {
        const trimmed = String(body || "").trim();
        if (!trimmed) return { kind: "image", tags: [], text: "" };

        const tokens = trimmed.split(/\s+/);
        const tags = [];
        let i = 0;
        while (i < tokens.length && tokens[i].charAt(0) === "#") {
            const parts = tokens[i].substring(1).split(",");
            for (let j = 0; j < parts.length; j++) {
                const tag = parts[j].trim();
                if (tag) tags.push(tag);
            }
            i++;
        }
        return { kind: "image", tags: tags, text: tokens.slice(i).join(" ") };
    }

    function parseSlash(body) {
        const m = /^\/([a-z]+)(?:\/([^\s]+))?(?:\s+([\s\S]*))?$/i.exec(body);
        if (!m) return { kind: "help" };
        const cmd = m[1].toLowerCase();
        const arg = m[2] || "";
        const rest = m[3] || "";
        switch (cmd) {
            case "tags": return { kind: "tags", filter: arg || rest };
            case "count": return { kind: "count" };
            case "help": return { kind: "help" };
            case "id": return { kind: "image", id: arg, text: rest };
            case "avatar": return { kind: "image", avatar: arg };
            case "placeholder": return { kind: "image", placeholder: arg };
            default: return { kind: "help" };
        }
    }

    function parseCommand(body) {
        const trimmed = String(body || "").trim();
        if (trimmed.charAt(0) === "/") return parseSlash(trimmed);
        const lower = trimmed.toLowerCase();
        if (lower === "help") return { kind: "help" };
        if (lower === "tags" || lower.indexOf("tags ") === 0) {
            return { kind: "tags", filter: trimmed.substring(4).trim() };
        }
        return parseTagsAndText(trimmed);
    }

    // -----------------------------------------------------------------------
    // URL building
    // -----------------------------------------------------------------------

    function enc(s) {
        return encodeURIComponent(String(s));
    }

    function buildPath(cmd) {
        if (cmd.kind === "tags") return "/api/tags";
        if (cmd.kind === "count") return "/api/count";
        if (cmd.kind === "help") return null;

        if (cmd.avatar) return "/avatar/" + enc(cmd.avatar);
        if (cmd.placeholder) return "/placeholder/" + enc(cmd.placeholder);

        if (cmd.id) {
            let path = "/cat/" + enc(cmd.id);
            if (cmd.text) path += "/says/" + enc(cmd.text);
            return path;
        }

        const tags = (cmd.tags || []).map(enc).join(",");
        if (tags && cmd.text) return "/cat/" + tags + "/says/" + enc(cmd.text);
        if (tags) return "/cat/" + tags;
        if (cmd.text) return "/cat/says/" + enc(cmd.text);
        return "/cat";
    }

    // -----------------------------------------------------------------------
    // download + save
    // -----------------------------------------------------------------------

    function sniff(bytes) {
        const b = function (i) { return bytes[i] & 0xff; };
        if (bytes.length >= 3 && b(0) === 0xff && b(1) === 0xd8 && b(2) === 0xff)
            return { mime: "image/jpeg", ext: "jpg" };
        if (bytes.length >= 8 && b(0) === 0x89 && b(1) === 0x50 && b(2) === 0x4e && b(3) === 0x47)
            return { mime: "image/png", ext: "png" };
        if (bytes.length >= 6 && b(0) === 0x47 && b(1) === 0x49 && b(2) === 0x46)
            return { mime: "image/gif", ext: "gif" };
        if (bytes.length >= 12 && b(0) === 0x52 && b(1) === 0x49 && b(2) === 0x46 && b(3) === 0x46
            && b(8) === 0x57 && b(9) === 0x45 && b(10) === 0x42 && b(11) === 0x50)
            return { mime: "image/webp", ext: "webp" };
        return null;
    }

    function pickKind(bytes, contentType) {
        const kind = sniff(bytes);
        if (kind) return kind;
        const ct = String(contentType || "").split(";")[0].trim().toLowerCase();
        if (ct.indexOf("image/") === 0) {
            let ext = ct.substring("image/".length);
            if (ext === "jpeg") ext = "jpg";
            if (ext === "svg+xml") ext = "svg";
            return { mime: ct, ext: ext };
        }
        return null;
    }

    function get(path) {
        const r = http.get(CONFIG.baseUrl + path, {
            headers: { "User-Agent": "AutoJS6-cat-bot" },
            timeout: CONFIG.timeoutMs
        });
        if (r.statusCode < 200 || r.statusCode >= 300)
            throw new Error("HTTP " + r.statusCode + " for " + path);
        return r;
    }

    function saveToGallery(bytes, mime, ext) {
        const resolver = context.getContentResolver();
        const name = "cat_" + Date.now() + "." + ext;
        const values = new android.content.ContentValues();
        values.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
        values.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mime);

        const pending = android.os.Build.VERSION.SDK_INT >= 29;
        if (pending) {
            values.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/AutoJS6CatBot");
            values.put(android.provider.MediaStore.MediaColumns.IS_PENDING,
                java.lang.Integer.valueOf(1));
        }

        const uri = resolver.insert(
            android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if (!uri) throw new Error("MediaStore insert failed");

        const out = resolver.openOutputStream(uri);
        if (!out) throw new Error("openOutputStream failed");
        try {
            out.write(bytes);
            out.flush();
        } finally {
            out.close();
        }

        if (pending) {
            const done = new android.content.ContentValues();
            done.put(android.provider.MediaStore.MediaColumns.IS_PENDING,
                java.lang.Integer.valueOf(0));
            resolver.update(uri, done, null, null);
        }
        return uri;
    }

    // -----------------------------------------------------------------------
    // provider send
    // -----------------------------------------------------------------------

    function callSend(extras) {
        const b = context.getContentResolver().call(
            android.net.Uri.parse(PROVIDER), "send", null, extras);
        if (!b) throw new Error("provider returned null");
        const err = b.getString("ari.wap.ERROR");
        if (err) throw new Error(err);
        if (!b.getBoolean("ok")) throw new Error("send returned ok=false");
    }

    function withRetry(fn) {
        let attempt = 0;
        while (true) {
            try {
                fn();
                return;
            } catch (e) {
                const msg = e && e.message ? e.message : String(e);
                if (msg.indexOf("rate limited") >= 0 && attempt < CONFIG.rateRetries) {
                    attempt++;
                    log("cat_bot: rate limited, retry " + attempt);
                    sleep(CONFIG.rateRetryMs);
                    continue;
                }
                throw e;
            }
        }
    }

    function sendAttachment(token, name, uri, mime, replyTo) {
        const extras = new android.os.Bundle();
        extras.putString("token", token);
        extras.putString("name", name || "");
        extras.putString("attachment", uri.toString());
        extras.putString("mime", mime);
        extras.putString("text", "");
        if (replyTo) extras.putString("reply_to", replyTo);
        withRetry(function () { callSend(extras); });
    }

    function sendText(token, name, text, replyTo) {
        const extras = new android.os.Bundle();
        extras.putString("token", token);
        extras.putString("name", name || "");
        extras.putString("text", text);
        if (replyTo) extras.putString("reply_to", replyTo);
        withRetry(function () { callSend(extras); });
    }

    // -----------------------------------------------------------------------
    // command execution
    // -----------------------------------------------------------------------

    const HELP = [
        "!cat — random cat",
        "!cat #tag1,tag2 — cat with tags",
        "!cat #tag1,tag2 text — tagged cat saying text",
        "!cat text — cat saying text",
        "!cat help — this help",
        "!cat tags [prefix] — list tags",
        "!cat /count — cat count",
        "!cat /id/<id> [text] — cat by id",
        "!cat /avatar/<seed> — avatar",
        "!cat /placeholder/<WxH> — placeholder",
        "Slash forms also work: /help, /tags, /count, /id/<id>, /avatar/<seed>, /placeholder/<WxH>"
    ].join("\n");

    function formatTags(raw, filter) {
        let tags;
        try {
            tags = JSON.parse(raw);
        } catch (e) {
            return String(raw).trim();
        }
        if (!Array.isArray(tags)) return String(raw).trim();
        if (filter) {
            const f = String(filter).toLowerCase();
            tags = tags.filter(function (t) {
                return String(t).toLowerCase().indexOf(f) === 0;
            });
        }
        const total = tags.length;
        const shown = tags.slice(0, CONFIG.maxTags);
        let out = shown.join(", ");
        if (total > shown.length) out += "\n… " + total + " total";
        return out || "no tags";
    }

    function formatCount(raw) {
        try {
            const o = JSON.parse(raw);
            if (o && typeof o.count !== "undefined") return String(o.count) + " cats";
        } catch (e) { /* ignore */ }
        return String(raw).trim();
    }

    function replyWithCat(token, name, cmd, replyTo) {
        const path = buildPath(cmd);
        const r = get(path);
        const bytes = r.body.bytes();
        if (!bytes || bytes.length === 0) throw new Error("empty image body");
        let contentType = "";
        try { contentType = String(r.body.contentType || ""); } catch (e) { /* ignore */ }
        const kind = pickKind(bytes, contentType);
        if (!kind) throw new Error("not an image (content-type: " + contentType + ")");

        const uri = saveToGallery(bytes, kind.mime, kind.ext);
        log("cat_bot: saved " + uri + " (" + bytes.length + " bytes, " + kind.mime + ")");

        try {
            sendAttachment(token, name, uri, kind.mime, replyTo);
            log("cat_bot: sent cat to " + (name || "chat"));
        } finally {
            if (!CONFIG.keepImages) {
                setTimeout(function () {
                    try {
                        context.getContentResolver().delete(uri, null, null);
                    } catch (e) {
                        logErr("delete", e);
                    }
                }, CONFIG.deleteAfterMs);
            }
        }
    }

    function execute(token, name, cmd, replyTo) {
        if (cmd.kind === "help") {
            sendText(token, name, HELP, replyTo);
            return;
        }
        if (cmd.kind === "tags") {
            const r = get("/api/tags");
            sendText(token, name, formatTags(r.body.string(), cmd.filter), replyTo);
            return;
        }
        if (cmd.kind === "count") {
            const r = get("/api/count");
            sendText(token, name, formatCount(r.body.string()), replyTo);
            return;
        }
        replyWithCat(token, name, cmd, replyTo);
    }

    // -----------------------------------------------------------------------
    // message handling
    // -----------------------------------------------------------------------

    function handlePayload(payload) {
        if (!payload || !payload.token) return;
        const token = payload.token;
        const name = payload.name || "";
        if (!allowed(name)) return;

        let list = payload.message;
        if (!list) return;
        if (!Array.isArray(list)) list = [list];

        for (let i = 0; i < list.length; i++) {
            const m = list[i];
            if (!m || m.from_me) continue;
            if (!remember(m.id)) continue;
            const body = triggerBody(m.text);
            if (body === null) continue;
            // quote only in group chats; 1:1 replies are sent without reply_to
            const replyTo = m.sender ? m.id : null;
            try {
                execute(token, name, parseCommand(body), replyTo);
            } catch (e) {
                logErr("reply", e);
            }
        }
    }

    // -----------------------------------------------------------------------
    // receiver
    // -----------------------------------------------------------------------

    const catFilter = new android.content.IntentFilter(ACTION);

    const catReceiver = new JavaAdapter(android.content.BroadcastReceiver, {
        onReceive: function (ctx, intent) {
            const raw = intent.getStringExtra(EXTRA_JSON);
            if (!raw) return;
            // onReceive runs on the main thread; do network + provider work elsewhere
            threads.start(function () {
                try {
                    handlePayload(JSON.parse(raw));
                } catch (e) {
                    logErr("payload", e);
                }
            });
        }
    });

    if (android.os.Build.VERSION.SDK_INT >= 33) {
        // the module app is a different app, so the receiver must be exported
        context.registerReceiver(catReceiver, catFilter,
            android.content.Context.RECEIVER_EXPORTED);
    } else {
        context.registerReceiver(catReceiver, catFilter);
    }
    log("cat_bot: listening for " + ACTION);

    // keep the script alive
    setInterval(function () {}, 1000);

    events.on("exit", function () {
        try {
            context.unregisterReceiver(catReceiver);
        } catch (e) {
            // already unregistered
        }
    });
})();
