import type { SupportedLocale } from "../../../config/env.config";
import { useAppConfig } from "../../../controllers/AppConfigContext";

/*
 * Chat strings. The app has no shared translation lookup (the landing page keeps
 * per-locale data objects), so the chat keeps its own table and follows the
 * app's current language through useAppConfig(). Arabic is a draft: a native
 * speaker must review it.
 */
const en = {
  chat: "Chat",
  announcements: "Announcements",
  general: "General",
  subjects: "Subjects",
  subjectRoom: "Subject room",
  onlyYourClass: "Only your class can see this room",
  members: "{n} members",
  messagePlaceholder: "Message the class...",
  messageRoomPlaceholder: "Message {room}...",
  message: "Message",
  send: "Send",
  attach: "Attach from Resources",
  today: "Today",
  yesterday: "Yesterday",
  newMessages: "{n} new messages",
  loadingEarlier: "Loading earlier messages",
  loadingRoom: "Loading messages…",
  startOfRoom: "This is the start of the room.",
  noMessagesYet: "No messages yet",
  reconnecting: "Reconnecting…",
  offline: "You are offline. Messages will not send.",
  sending: "Sending",
  sent: "Sent",
  notSent: "Not sent",
  retry: "Retry",
  leader: "Leader",
  moderator: "Moderator",
  roomLocked: "This room is locked. You can read but not send.",
  messageRemoved: "Message removed",
  soon: "soon",
  focus: "Focus",
  open: "Open",
  rooms: "Rooms",
  muteRoom: "Mute room",
  muted: "muted",
  locked: "locked",
  search: "Search",
  roomMenu: "Room menu",
  replies: "{n} replies",
  oneReply: "1 reply",
  charCount: "{n}/{max}",
  sheet: "Sheet",
  lab: "Lab",
  lecture: "Lecture",
  updated: "Updated",
  removed: "Removed",
  noLongerAvailable: "No longer available",
  announcement: "Announcement",
  errValidation: "The message was not accepted.",
  errForbidden: "You can't send in this room.",
  errOffline: "You are offline.",
  errTimeout: "No answer from the server.",
  errGeneric: "Could not send right now.",
  roomsError: "Could not load the rooms.",
  notMember: "You are not a member of this class.",
  noAuth: "Please sign in to access Class Chat.",
  signIn: "Sign in",
  checkingSession: "Checking your session…",
  historyError: "Could not load messages.",
  conversation: "{room} conversation",
};

export type ChatStringKey = keyof typeof en;

const ar: Record<ChatStringKey, string> = {
  chat: "الشات",
  announcements: "إعلانات",
  general: "عام",
  subjects: "المواد",
  subjectRoom: "غرفة مادة",
  onlyYourClass: "الدفعة بس هي اللي تشوف الغرفة دي",
  members: "{n} عضو",
  messagePlaceholder: "اكتب للدفعة...",
  messageRoomPlaceholder: "اكتب في {room}...",
  message: "الرسالة",
  send: "إرسال",
  attach: "أرفق من المكتبة",
  today: "النهارده",
  yesterday: "امبارح",
  newMessages: "{n} رسائل جديدة",
  loadingEarlier: "بنحمّل الرسائل الأقدم",
  loadingRoom: "بنحمّل الرسائل…",
  startOfRoom: "دي بداية الغرفة.",
  noMessagesYet: "مفيش رسائل لسه",
  reconnecting: "بنعيد الاتصال…",
  offline: "مفيش إنترنت. الرسائل مش هتتبعت.",
  sending: "بيتبعت",
  sent: "اتبعتت",
  notSent: "ماتبعتتش",
  retry: "حاول تاني",
  leader: "ليدر",
  moderator: "مشرف",
  roomLocked: "الغرفة مقفولة دلوقتي. تقدر تقرا بس مش تكتب.",
  messageRemoved: "الرسالة اتشالت",
  soon: "قريبًا",
  focus: "تركيز",
  open: "افتح",
  rooms: "الغرف",
  muteRoom: "كتم الغرفة",
  muted: "مكتومة",
  locked: "مقفولة",
  search: "بحث",
  roomMenu: "قائمة الغرفة",
  replies: "{n} ردود",
  oneReply: "رد واحد",
  charCount: "{n}/{max}",
  sheet: "شيت",
  lab: "لاب",
  lecture: "محاضرة",
  updated: "اتحدّث",
  removed: "اتشال",
  noLongerAvailable: "مش متاح دلوقتي",
  announcement: "إعلان",
  errValidation: "الرسالة مااتقبلتش.",
  errForbidden: "مش مسموح تبعت في الغرفة دي.",
  errOffline: "مفيش إنترنت.",
  errTimeout: "السيرفر مارَدّش.",
  errGeneric: "مقدرناش نبعت دلوقتي.",
  roomsError: "مقدرناش نحمّل الغرف.",
  notMember: "إنت مش عضو في الدفعة دي.",
  noAuth: "سجّل دخولك عشان تقدر تدخل شات الدفعة.",
  signIn: "تسجيل الدخول",
  checkingSession: "بنتأكد من الجلسة…",
  historyError: "مقدرناش نحمّل الرسائل.",
  conversation: "محادثة {room}",
};

export const CHAT_STRINGS: Record<
  SupportedLocale,
  Record<ChatStringKey, string>
> = {
  en,
  ar,
};

export type ChatTranslate = (
  key: ChatStringKey,
  vars?: Record<string, string | number>,
) => string;

export function makeChatT(locale: SupportedLocale): ChatTranslate {
  const table = CHAT_STRINGS[locale] ?? en;
  return (key, vars) => {
    let text = table[key] ?? en[key];
    if (vars) {
      for (const [name, value] of Object.entries(vars)) {
        text = text.split(`{${name}}`).join(String(value));
      }
    }
    return text;
  };
}

export function useChatT(): {
  t: ChatTranslate;
  locale: SupportedLocale;
  dir: "rtl" | "ltr";
} {
  const { locale } = useAppConfig();
  return {
    t: makeChatT(locale),
    locale,
    dir: locale === "ar" ? "rtl" : "ltr",
  };
}

/** Intl locale for times and dates. Latin digits, matching the design. */
export function intlLocale(locale: SupportedLocale): string {
  return locale === "ar" ? "ar-EG-u-nu-latn" : "en-GB";
}
