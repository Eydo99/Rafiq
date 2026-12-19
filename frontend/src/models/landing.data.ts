import { SupportedLocale } from "../config/env.config";
import { LandingPageResponseDto } from "./interfaces/landing.dto";

const EN_LANDING_CONTENT: LandingPageResponseDto = {
  locale: "en",
  navLinks: [
    { id: "features", label: "Features", href: "#features", isActive: true },
    { id: "resources", label: "Resources", href: "/resources" },
    { id: "works", label: "How it works", href: "#works" },
    { id: "leaders", label: "For leaders", href: "#leaders" },
    { id: "faq", label: "FAQ", href: "#faq" },
  ],
  navActions: {
    loginLabel: "Log in",
    loginHref: "/login",
    signupLabel: "Sign up",
    signupHref: "/signup",
    toggleThemeAriaLabel: "Toggle dark mode",
    switchLanguageAriaLabel: "Switch language",
  },
  hero: {
    eyebrow: "رفيق · YOUR COLLEGE COMPANION",
    titleLine1: "Every student needs",
    titleHighlight: "a Rafiq.",
    description:
      "Your comfortable workspace, and the friend you meet after a long, frustrating day. Rafiq collects your class's sheets, lectures and deadlines, handles the boring and stressful parts, and helps you study, so you can just do the work.",
    primaryCtaLabel: "Meet your Rafiq",
    primaryCtaHref: "#features",
    helperNote: "Two minutes to start. Your class can join you later.",
    offYourPlateLabel: "Off your plate:",
    offYourPlateTags: [
      { id: "lost-sheets", label: "Lost sheets" },
      { id: "moving-deadlines", label: "Moving deadlines" },
      { id: "exam-panic", label: "Exam panic" },
      { id: "studying-alone", label: "Studying alone" },
    ],
    archCaption:
      "Rawi · Fajr · Rafiq · Malik · Nagham — your academic companions",
  },
  threePillars: {
    eyebrow: "YOUR SPACE, YOUR CLASS, YOUR RAFIQ",
    heading: "Everything together, without the chase.",
    cards: [
      {
        id: "handled-for-you",
        iconType: "calendar",
        title: "Handled for you",
        description:
          "Your class leader shares once. Sheets, labs and deadlines show up on their own, and Rafiq keeps track of what's urgent.",
        colorVariant: "brick",
      },
      {
        id: "your-own-space",
        iconType: "notebook",
        title: "Your own space",
        description:
          "Read lectures, write notes, solve in a notebook, and learn from an AI professor who explains any lecture step by step.",
        colorVariant: "teal",
      },
      {
        id: "your-people",
        iconType: "chat",
        title: "Your people",
        description:
          "Your class finally has one home. A chat for everyone and a room for each subject, tips from seniors who already passed your courses, resources your classmates say actually helped, and small squads for the problem nobody can crack alone.",
        colorVariant: "navy",
      },
    ],
  },
  studentAndLeader: {
    sharedPreviewCards: [
      {
        id: "today",
        title: "Today",
        subtitle: "3 things waiting",
        variant: "default",
      },
      {
        id: "sheet-3",
        title: "Sheet 3 ready",
        subtitle: "Shared with your class",
        variant: "default",
      },
      {
        id: "exam-6",
        title: "Exam in 6 days",
        subtitle: "Start with chapter four",
        variant: "urgent-brick",
      },
    ],
    student: {
      eyebrow: "FOR STUDENTS",
      heading: "A space that feels like yours.",
      bullets: [
        "No more digging through group chats for the latest sheet",
        "When there's too much, Rafiq tells you what to do first and what can wait",
        "Reminders that nudge you, never shame you",
        "Lessons and quizzes from your own lectures",
      ],
    },
    leader: {
      eyebrow: "FOR CLASS LEADERS",
      heading: "Run your class? Same account, one extra mode.",
      description:
        "If you're the class leader (رئيس الدفعة), switch to Leader mode: upload sheets, labs and lectures once, set deadlines, post announcements. No more digging through the group chat.",
      bullets: [
        "Publish once, everyone is synced",
        "Edits show old → new to every member",
        "A class chat that replaces the WhatsApp group",
      ],
    },
  },
  howItWorks: {
    eyebrow: "HOW IT WORKS",
    heading: "Sound familiar?",
    subheading: "Here's the same day, with a Rafiq.",
    steps: [
      {
        stepNumber: 1,
        painPointQuote:
          "Sheet 3 is somewhere in the group, under all the unread messages. Did the deadline move?",
        solutionTitle: "Your leader shares once.",
        solutionBody:
          "Sheets, labs and lectures land in your space by themselves. If a deadline moves, you see old → new and your day adjusts. Nothing to dig for.",
      },
      {
        stepNumber: 2,
        painPointQuote:
          "Five deadlines. One exam that decides your grade. So you open your phone instead.",
        solutionTitle: "Rafiq carries the heavy part.",
        solutionBody:
          "It sorts what's urgent from what can wait and shrinks the first step to five minutes. Reminders nudge, never shame. When the week is impossible, it tells you honestly what to drop.",
      },
      {
        stepNumber: 3,
        painPointQuote:
          "Problem 3 won't budge. The lecture made no sense. Everyone's asleep.",
        solutionTitle: "You're never stuck alone.",
        solutionBody:
          "Open the lecture, write in your notebook, ask the AI professor to explain it again, or tap your study squad. Seniors already left tips for this course.",
      },
    ],
    bottomCalmNote: "Now breathe. You just study.",
  },
  faq: {
    eyebrow: "FAQ",
    heading: "Questions,\nanswered.",
    subheading: "Still wondering something? We're here to help.",
    items: [
      {
        id: "faq-free",
        question: "Is Rafiq free?",
        answer: "Rafiq is free while we pilot it with real classes.",
      },
      {
        id: "faq-class",
        question: "Do I need a class to use it?",
        answer:
          "No. Pick your courses, add your exams and sheets, and use the planner, Study Room and notes on your own. Join a class later and your work merges instead of duplicating.",
      },
      {
        id: "faq-create-class",
        question: "Who can create a class?",
        answer:
          "Any student can request the class-leader role; an admin approves it. Leaders are students too: same account, switch modes.",
      },
      {
        id: "faq-privacy-chats",
        question: "Does Rafiq read my WhatsApp or Telegram?",
        answer:
          "No. Rafiq never reads your personal chats. Only what a leader publishes or you upload is processed.",
      },
      {
        id: "faq-ai-accuracy",
        question: "Is the AI always right?",
        answer:
          "No. Lessons and quizzes are labelled 'generated', cite the lecture pages, and you can report mistakes.",
      },
      {
        id: "faq-data-private",
        question: "Is my data private?",
        answer:
          "Your notes and solutions stay private. Classmates see only status, never your answers. You can delete your account and all data at any time.",
      },
    ],
  },
  closingCta: {
    quote: "No academic story is complete without a Rafiq.",
    quoteAuthor: "رفيق · Rafiq",
    heading: "Ready to meet your Rafiq?",
    buttonLabel: "Get started",
    buttonHref: "#features",
  },
  footer: {
    tagline: "No academic story is complete without a Rafiq.",
    copyright: "© 2026 Rafiq",
    columns: [
      {
        id: "about-us",
        title: "About us",
        links: [
          { label: "Our story", href: "#" },
          { label: "How it works", href: "#works" },
          { label: "FAQ", href: "#faq" },
        ],
      },
      {
        id: "contact",
        title: "Contact",
        links: [
          { label: "hello@rafiq.app", href: "mailto:hello@rafiq.app" },
          { label: "Send feedback", href: "#" },
        ],
      },
      {
        id: "accounts",
        title: "Accounts",
        links: [
          { label: "Instagram", href: "#" },
          { label: "Facebook", href: "#" },
          { label: "X", href: "#" },
          { label: "LinkedIn", href: "#" },
        ],
      },
      {
        id: "legal",
        title: "Legal",
        links: [
          { label: "Terms", href: "#" },
          { label: "Privacy", href: "#" },
          { label: "Copyright and takedown", href: "#" },
        ],
      },
    ],
  },
};

const AR_LANDING_CONTENT: LandingPageResponseDto = {
  locale: "ar",
  navLinks: [
    { id: "features", label: "المميزات", href: "#features", isActive: true },
    { id: "resources", label: "المكتبة", href: "/resources" },
    { id: "works", label: "كيف يعمل", href: "#works" },
    { id: "leaders", label: "لرؤساء الدفعات", href: "#leaders" },
    { id: "faq", label: "الأسئلة الشائعة", href: "#faq" },
  ],
  navActions: {
    loginLabel: "تسجيل الدخول",
    loginHref: "/login",
    signupLabel: "إنشاء حساب",
    signupHref: "/signup",
    toggleThemeAriaLabel: "تبديل الوضع الليلي",
    switchLanguageAriaLabel: "تغيير اللغة",
  },
  hero: {
    eyebrow: "رفيق · رفيقك الجامعي",
    titleLine1: "كل طالب يحتاج",
    titleHighlight: "إلى رفيق.",
    description:
      "مساحتك المريحة، والصديق الذي تلقاه بعد يوم طويل ومرهق. يجمع رفيق شيتات دفعتك ومحاضراتها ومواعيد التسليم، ويتولى الجزء الممل والمقلق، ويساعدك على المذاكرة لتتفرغ أنت للإنجاز.",
    primaryCtaLabel: "تعرّف على رفيقك",
    primaryCtaHref: "#features",
    helperNote: "دقيقتان للبدء، ويمكن لدفعتك الانضمام لاحقاً.",
    offYourPlateLabel: "انسَ تماماً:",
    offYourPlateTags: [
      { id: "lost-sheets", label: "ضياع الشيتات" },
      { id: "moving-deadlines", label: "تغيّر المواعيد" },
      { id: "exam-panic", label: "توتر الامتحانات" },
      { id: "studying-alone", label: "المذاكرة وحيداً" },
    ],
    archCaption: "راوي · فجر · رفيق · مالك · نغم — رفاق رحلتك الجامعية",
  },
  threePillars: {
    eyebrow: "مساحتك، دفعتك، رفيقك",
    heading: "كل شيء في مكان واحد، بلا عناء البحث.",
    cards: [
      {
        id: "handled-for-you",
        iconType: "calendar",
        title: "مُرتّب من أجلك",
        description:
          "يشارك رئيس الدفعة مرة واحدة فقط. تظهر الشيتات والمعامل والمواعيد تلقائياً، ويتابع رفيق ما هو عاجل ومهم.",
        colorVariant: "brick",
      },
      {
        id: "your-own-space",
        iconType: "notebook",
        title: "مساحتك الخاصة",
        description:
          "اقرأ المحاضرات، دوّن ملاحظاتك، حل في دفترك، وتعلّم مع أستاذ ذكاء اصطناعي يشرح أي محاضرة خطوة بخطوة.",
        colorVariant: "teal",
      },
      {
        id: "your-people",
        iconType: "chat",
        title: "مجتمع دفعتك",
        description:
          "أخيراً بيت واحد لدفعتك. محادثة للجميع وغرفة لكل مادة، نصائح من الدفعات الأكبر، ومصادر أوصى بها زملاؤك، ومجموعات صغيرة لحل المسائل الصعبة معاً.",
        colorVariant: "navy",
      },
    ],
  },
  studentAndLeader: {
    sharedPreviewCards: [
      {
        id: "today",
        title: "اليوم",
        subtitle: "3 مهام بانتظارك",
        variant: "default",
      },
      {
        id: "sheet-3",
        title: "الشيت الثالث جاهز",
        subtitle: "تمت مشاركته مع دفعتك",
        variant: "default",
      },
      {
        id: "exam-6",
        title: "امتحان بعد 6 أيام",
        subtitle: "ابدأ بالفصل الرابع",
        variant: "urgent-brick",
      },
    ],
    student: {
      eyebrow: "للطلاب",
      heading: "مساحة تشبهك وتشعر أنها لك.",
      bullets: [
        "لا مزيد من التنقيب في مجموعات الدردشة عن آخر شيت",
        "عندما تتراكم المهام، يخبرك رفيق بما تبدأ به وما يمكن تأجيله",
        "تذكيرات لطيفة تشجعك ولا تشعرك بالتقصير",
        "دروس واختبارات قصيرة مستخرجة من محاضراتك نفسها",
      ],
    },
    leader: {
      eyebrow: "لرؤساء الدفعات",
      heading: "تدير دفعتك؟ نفس الحساب، بوضع إضافي واحد.",
      description:
        "إذا كنت رئيس الدفعة، انتقل إلى وضع القائد: ارفع الشيتات والمعامل والمحاضرات مرة واحدة، حدد المواعيد، وانشر الإعلانات دون فوضى المجموعات.",
      bullets: [
        "انشر مرة واحدة، ويتزامن الجميع فوراً",
        "تظهر التعديلات (القديم ← الجديد) لكل طالب بوضوح",
        "محادثة دفعة منظمة تغنيك عن مجموعات واتساب",
      ],
    },
  },
  howItWorks: {
    eyebrow: "كيف يعمل",
    heading: "يبدو مألوفاً؟",
    subheading: "إليك اليوم نفسه، ولكن مع رفيق.",
    steps: [
      {
        stepNumber: 1,
        painPointQuote:
          "الشيت الثالث ضائع في المجموعة تحت مئات الرسائل غير المقروءة. هل تغيّر موعد التسليم؟",
        solutionTitle: "رئيس دفعتك يشارك مرة واحدة.",
        solutionBody:
          "تصل الشيتات والمعامل والمحاضرات إلى مساحتك تلقائياً. وإذا تغيّر موعد، ترى القديم ← الجديد ويتعدل جدول يومك دون أي بحث.",
      },
      {
        stepNumber: 2,
        painPointQuote:
          "خمسة مواعيد تسليم، وامتحان يحدد تقديرك... فتفتح هاتفك للهروب من الضغط.",
        solutionTitle: "رفيق يحمل عنك الجزء الثقيل.",
        solutionBody:
          "يرتب العاجل وما يمكن الانتظار عليه، ويبسّط الخطوة الأولى إلى خمس دقائق فقط. وعندما يكون الأسبوع مستحيلاً، يخبرك بصدق بما يمكن تخفيفه.",
      },
      {
        stepNumber: 3,
        painPointQuote:
          "المسألة الثالثة مستعصية، والمحاضرة غير واضحة، والجميع نائمون.",
        solutionTitle: "لن تعلق وحدك أبداً.",
        solutionBody:
          "افتح المحاضرة، اكتب في دفترك، اطلب من الأستاذ الذكي شرحها مجدداً، أو تواصل مع مجموعة مذاكرتك ونصائح الدفعات السابقة.",
      },
    ],
    bottomCalmNote: "والآن خذ نفساً عميقاً.. وتفرّغ للمذاكرة فقط.",
  },
  faq: {
    eyebrow: "الأسئلة الشائعة",
    heading: "أسئلتك،\nبإجابات واضحة.",
    subheading: "لا يزال لديك سؤال؟ نحن هنا للمساعدة.",
    items: [
      {
        id: "faq-free",
        question: "هل رفيق مجاني؟",
        answer:
          "نعم، رفيق مجاني بالكامل خلال فترة التجربة مع الدفعات الجامعية.",
      },
      {
        id: "faq-class",
        question: "هل أحتاج إلى دفعة لاستخدامه؟",
        answer:
          "لا. اختر موادك، أضف امتحاناتك وشيتاتك، واستخدم المخطط وغرفة المذاكرة والملاحظات بمفردك. وعند انضمامك لدفعة لاحقاً يتم دمج عملك دون تكرار.",
      },
      {
        id: "faq-create-class",
        question: "من يمكنه إنشاء دفعة؟",
        answer:
          "يمكن لأي طالب طلب صلاحية رئيس الدفعة ويوافق عليها المشرف. رؤساء الدفعات طلاب أيضاً؛ نفس الحساب مع تبديل الوضع.",
      },
      {
        id: "faq-privacy-chats",
        question: "هل يقرأ رفيق محادثاتي على واتساب أو تيليجرام؟",
        answer:
          "إطلاقاً. لا يقرأ رفيق محادثاتك الشخصية أبداً. يتم فقط معالجة ما ينشره رئيس الدفعة أو ما ترفعه أنت بنفسك.",
      },
      {
        id: "faq-ai-accuracy",
        question: "هل الذكاء الاصطناعي مصيب دائماً؟",
        answer:
          "لا. يتم تمييز الدروس والاختبارات بأنها مولّدة آلياً مع الإشارة لصفحات المحاضرة، ويمكنك الإبلاغ عن أي خطأ.",
      },
      {
        id: "faq-data-private",
        question: "هل بياناتي خاصة؟",
        answer:
          "ملاحظاتك وحلولك تبقى خاصة بك تماماً. يرى زملاؤك حالة الإنجاز فقط وليس إجاباتك، ويمكنك حذف حسابك وبياناتك في أي وقت.",
      },
    ],
  },
  closingCta: {
    quote: "لا تكتمل أي قصة أكاديمية بدون رفيق.",
    quoteAuthor: "رفيق · Rafiq",
    heading: "مستعد للقاء رفيقك؟",
    buttonLabel: "ابدأ الآن",
    buttonHref: "#features",
  },
  footer: {
    tagline: "لا تكتمل أي قصة أكاديمية بدون رفيق.",
    copyright: "© 2026 رفيق",
    columns: [
      {
        id: "about-us",
        title: "عن رفيق",
        links: [
          { label: "قصتنا", href: "#" },
          { label: "كيف يعمل", href: "#works" },
          { label: "الأسئلة الشائعة", href: "#faq" },
        ],
      },
      {
        id: "contact",
        title: "تواصل معنا",
        links: [
          { label: "hello@rafiq.app", href: "mailto:hello@rafiq.app" },
          { label: "أرسل ملاحظاتك", href: "#" },
        ],
      },
      {
        id: "accounts",
        title: "حساباتنا",
        links: [
          { label: "Instagram", href: "#" },
          { label: "Facebook", href: "#" },
          { label: "X", href: "#" },
          { label: "LinkedIn", href: "#" },
        ],
      },
      {
        id: "legal",
        title: "قانوني",
        links: [
          { label: "الشروط", href: "#" },
          { label: "الخصوصية", href: "#" },
          { label: "حقوق النشر والإزالة", href: "#" },
        ],
      },
    ],
  },
};

export const LANDING_CONTENT_BY_LOCALE: Readonly<
  Record<SupportedLocale, LandingPageResponseDto>
> = Object.freeze({
  en: EN_LANDING_CONTENT,
  ar: AR_LANDING_CONTENT,
});
