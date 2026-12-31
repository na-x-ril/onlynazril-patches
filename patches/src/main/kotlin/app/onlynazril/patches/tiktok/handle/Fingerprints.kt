package app.onlynazril.patches.tiktok.handle

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.methodCall
import app.morphe.patcher.util.getReference
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

/**
 * Anchors for the handle, region and post-time patch.
 *
 * The models and the components this patch writes through are real-named ByteDance classes, so
 * those hold across builds. Everything obfuscated around them (the binder's state type, the comment
 * cell's date writer, the poll row's date writer, the mention insert) is matched by shape: a
 * signature, or the pair of calls its body makes. Obfuscated names from older builds appear in the
 * notes only as evidence that the shape survived a rename.
 */

/** The displayed name of a user, the one field every surface reads. */
internal val UserGetNicknameFingerprint = Fingerprint(
    definingClass = "Lcom/ss/android/ugc/aweme/profile/model/User;",
    name = "getNickname",
    returnType = "Ljava/lang/String;",
    parameters = emptyList(),
)

/**
 * The reply target's name. TikTok writes a reply line from this getter, bypassing
 * `User.getNickname()`, so the reply name has to be stamped here too.
 */
internal val CommentReplyToNickNameFingerprint = Fingerprint(
    definingClass = COMMENT_MODEL,
    name = "getReplyToNickName",
    returnType = "Ljava/lang/String;",
    parameters = emptyList(),
)

/**
 * The author-info component's view creation: the root view of the header.
 *
 * Its own text setter (`rs`) is not the write path: the smali shows no call to it from inside the
 * class, and the post-time view is reached by id (`tv_post_time`). So the view is taken here, once
 * per component, and each bind re-applies to it.
 */
internal val AuthorInfoViewFingerprint = Fingerprint(
    definingClass = "Lcom/ss/android/ugc/aweme/feed/assem/videoauthorinfo/VideoAuthorInfoRelationAssem;",
    name = "onViewCreated",
    returnType = "V",
    parameters = listOf("Landroid/view/View;"),
)

/**
 * The header's per-item renderer: the `(Aweme) -> V` method that calls another one.
 *
 * Three methods in the class take an Aweme and return void (`cs`, `ts`, `ys` on 47.0.3). Only this
 * one calls another `(Aweme) -> V` method on itself, so the call it makes is the anchor, not its
 * obfuscated name.
 *
 * This is where the item is taken from: reading "the component's current item" returns the
 * neighbouring video once the feed starts prefetching, which is what made the For You feed show
 * another video's region and age while search and DM (no prefetch) looked right.
 */
internal val AuthorInfoItemFingerprint = Fingerprint(
    definingClass = "Lcom/ss/android/ugc/aweme/feed/assem/videoauthorinfo/VideoAuthorInfoRelationAssem;",
    returnType = "V",
    parameters = listOf(ITEM),
    filters = listOf(
        methodCall(
            definingClass = "this",
            returnType = "V",
            parameters = listOf(ITEM),
            opcode = Opcode.INVOKE_VIRTUAL,
        ),
    ),
)

/**
 * The header's nickname renderers: every void method in the author-info component that reads
 * `User.getNickname()` and writes a `TextView`.
 *
 * The item renderer above calls one of these, and the reused bind entry point calls another. Both
 * must carry the feed marker too: the item renderer's marker returns before the nickname pass, so
 * without these anchors the name getter still falls back to a stack capture on every call.
 */
internal val AuthorInfoNameFingerprint = Fingerprint(
    definingClass = "Lcom/ss/android/ugc/aweme/feed/assem/videoauthorinfo/VideoAuthorInfoRelationAssem;",
    returnType = "V",
    custom = { method, _ ->
        val references = method.implementation?.instructions?.mapNotNull {
            it.getReference<MethodReference>()
        } ?: emptyList()
        references.any { it.definingClass == USER_MODEL && it.name == "getNickname" } &&
            references.any { it.definingClass == TEXT_VIEW && it.name == "setText" }
    },
)

/**
 * The comment list's per-item bind: the method that fills a comment's time.
 *
 * The cell is `BaseCommentCell`, reached as `CommentSecondaryItemCell#onBindItemView ->
 * BaseCommentCell#W6`, with the name built in `R5` and the time written here. A device log named
 * this chain, and also showed the region never moving while the hook pointed at the
 * `now.interaction` cell, which this list does not use.
 *
 * Matched on the calls and not on the method's name: the method is obfuscated (`G8` on 47.0.3) and
 * writes the time twice, in two branches.
 */
internal val CommentListDateFingerprint = Fingerprint(
    definingClass = "Lcom/ss/android/ugc/aweme/commentv2/commentlist/powercell/BaseCommentCell;",
    returnType = "V",
    custom = { method, _ ->
        val references = method.implementation?.instructions?.mapNotNull {
            it.getReference<MethodReference>()
        } ?: emptyList()
        references.any { it.definingClass == COMMENT_MODEL && it.name == "getCreateTime" } &&
            references.any { it.definingClass == TEXT_VIEW && it.name == "setText" }
    },
)

/**
 * The poll row's own date write: `(PollInfo) -> void` reads the poll's `createTime` and hands the
 * formatted string to a `TextView`. The row is real-named; the method name moves (`H6` on 47.9.1,
 * `Z6` on 47.7.1), so the field read and the text write are the anchor.
 */
internal val PollDateFingerprint = Fingerprint(
    definingClass = POLL_CELL,
    returnType = "V",
    parameters = listOf(POLL_INFO),
    custom = { method, _ ->
        val instructions = method.implementation?.instructions ?: emptyList()
        val readsCreateTime = instructions.any { instruction ->
            instruction.opcode == Opcode.IGET_OBJECT &&
                instruction.getReference<FieldReference>()?.let {
                    it.definingClass == POLL_INFO && it.name == "createTime"
                } == true
        }
        val writesText = instructions.any { instruction ->
            instruction.getReference<MethodReference>()?.let {
                it.definingClass == TEXT_VIEW && it.name == "setText"
            } == true
        }
        readsCreateTime && writesText
    },
)

/**
 * The reposts sheet row's own time write: the method that formats the repost's create time in
 * seconds to milliseconds and hands the relative string to its time `TextView`. The cell is
 * real-named; the method name is obfuscated, so the `toMillis` conversion beside the text write
 * is the anchor.
 */
internal val RepostTimeWriteFingerprint = Fingerprint(
    definingClass = REPOST_CELL,
    returnType = "V",
    custom = { method, _ ->
        val references = method.implementation?.instructions?.mapNotNull {
            it.getReference<MethodReference>()
        } ?: emptyList()
        references.any {
            it.definingClass == TIME_UNIT && it.name == "toMillis"
        } && references.any { it.definingClass == TEXT_VIEW && it.name == "setText" }
    },
)

/**
 * The search user row's second-line writer: a posted `Runnable` whose `run()` carries the
 * `bindSecondLine` trace string and delegates to the method that ellipsizes the unique-id line
 * into its `TextView`. The holder and runnable classes are obfuscated, so the trace string inside
 * `run()` is the anchor; it is the only such method on 48.3.3. Hooking the click/analytics bind
 * instead stamps an empty line, because this writer runs later, from a posted runnable.
 */
internal val SearchUserRowWriteFingerprint = Fingerprint(
    returnType = "V",
    parameters = emptyList(),
    name = "run",
    custom = { method, _ ->
        method.implementation?.instructions?.any { instruction ->
            instruction.getReference<StringReference>()?.string
                ?.contains("bindSecondLine") == true
        } ?: false
    },
)

/**
 * The comment composer's mention insert: `(int, name, uid, secUid, tako) -> boolean`.
 *
 * The name it inserts is appended to a literal "@" by the method itself. `HandleDelegate` already
 * stamps names with their own "@", so the duplicate is dropped here before the app adds its one.
 * The signature is unique in the APK on 47.7.1 through 47.9.1, so the class is not part of the
 * match.
 */
internal val CommentMentionFingerprint = Fingerprint(
    returnType = "Z",
    parameters = listOf(
        "I",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Z",
    ),
    custom = { method, _ ->
        val instructions = method.implementation?.instructions ?: emptyList()
        val prefixed = instructions.any { instruction ->
            (instruction.opcode == Opcode.CONST_STRING ||
                instruction.opcode == Opcode.CONST_STRING_JUMBO) &&
                instruction.getReference<StringReference>()?.string == "@"
        }
        val buildsSpan = instructions.any { instruction ->
            instruction.getReference<MethodReference>()?.let {
                it.definingClass == MENTION_SPAN && it.name == "<init>"
            } == true
        }
        prefixed && buildsSpan
    },
)

/**
 * The comment cell's bind: `BaseCommentCell#onBindItemView`, real-named in the app. Hooked only to
 * mark the surface for the duration of the bind, so the name renderer does not walk the stack for
 * every comment cell.
 */
internal val CommentCellBindFingerprint = Fingerprint(
    definingClass = "Lcom/ss/android/ugc/aweme/commentv2/commentlist/powercell/BaseCommentCell;",
    name = "onBindItemView",
    returnType = "V",
    custom = { method, _ -> method.implementation != null },
)

/**
 * Comment bind entry points outside the main list. They render the same nickname and reply
 * getters, so they carry the comment marker for the same reason as `BaseCommentCell`.
 */
internal val OtherCommentBindFingerprints: List<Fingerprint> = listOf(
    Fingerprint(
        definingClass = "Lcom/ss/android/ugc/aweme/lemon/comment/powercell/Lemon8BaseCommentCell;",
        name = "onBindItemView",
        returnType = "V",
        custom = { method, _ -> method.implementation != null },
    ),
    Fingerprint(
        definingClass = "Lcom/ss/android/ugc/now/interaction/assem/CommentCell;",
        name = "onBindItemView",
        returnType = "V",
        custom = { method, _ -> method.implementation != null },
    ),
    Fingerprint(
        definingClass = "Lcom/ss/android/ugc/now/interaction/assem/BubbleCommentCell;",
        name = "onBindItemView",
        returnType = "V",
        custom = { method, _ -> method.implementation != null },
    ),
)

private const val MENTION_SPAN = "Lcom/ss/android/ugc/aweme/comment/widgets/MentionSpan;"

private const val USER_MODEL = "Lcom/ss/android/ugc/aweme/profile/model/User;"
private const val COMMENT_MODEL = "Lcom/ss/android/ugc/aweme/comment/model/Comment;"
private const val POLL_CELL =
    "Lcom/ss/android/ugc/aweme/commentv2/commentlist/powercell/PollCell;"
private const val POLL_INFO = "Lcom/ss/android/ugc/aweme/comment/model/PollInfo;"
private const val TEXT_VIEW = "Landroid/widget/TextView;"
private const val TIME_UNIT = "Ljava/util/concurrent/TimeUnit;"
private const val REPOST_CELL =
    "Lcom/ss/android/ugc/aweme/upvote/detail/replypanel/list/BaseRepostCell;"

private const val ITEM = "Lcom/ss/android/ugc/aweme/feed/model/Aweme;"
