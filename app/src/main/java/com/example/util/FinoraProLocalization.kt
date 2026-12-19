package com.example.util

/** Finora Pro copy follows the app's selected language, independent of the device locale. */
enum class ProText(val fa: String, val en: String) {
    TITLE("فینورا پرو", "Finora Pro"),
    SETTINGS("مشاهده وضعیت و امکانات پرو", "View Pro status and features"),
    INTRO("امکانات پیشرفته مدیریت مالی فینورا را با دسترسی مادام‌العمر تجربه کنید.", "Explore Finora’s advanced finance features with lifetime access."),
    BENEFITS("امکانات پرو", "Pro benefits"),
    UNLIMITED("تراکنش‌های نامحدود", "Unlimited transactions"),
    FEATURES("همه امکانات فعلی و آینده پرو", "All current and future Pro features"),
    LIFETIME("خرید یک‌باره با دسترسی مادام‌العمر", "One-time purchase for lifetime access"),
    NO_RENEWAL("بدون اشتراک و تمدید خودکار", "No subscription or automatic renewal"),
    PRICE("۲۹۹٬۰۰۰ تومان", "299,000 Toman"),
    STATUS("وضعیت دسترسی", "Access status"),
    INACTIVE("فعال‌سازی هنوز انجام نشده است", "Monetization is not activated"),
    TRIAL("دوره آزمایشی فعال", "Trial active"),
    TRIAL_INTRO_TITLE("آشنایی با دوره آزمایشی رایگان", "About the Free Trial"),
    TRIAL_INTRO_ACCESS("در نسخه‌های دارای فعال‌سازی، دوره آزمایشی ۷ روزه دسترسی کامل به پرو می‌دهد. سپس اعتبار رایگان اعمال می‌شود.", "When enabled, the 7-day trial provides full Pro access. The Free allowance applies afterward."),
    TRIAL_INTRO_PAYMENT("اشتراک یا پرداخت دوره‌ای خودکار وجود ندارد. این نسخه آزمایشی هنوز دوره را فعال نمی‌کند.", "There is no automatic subscription or recurring payment. This preview does not start the trial."),
    TRIAL_TIME("%s زمان باقی‌مانده", "%s remaining"),
    DAYS_HOURS("%s روز و %s ساعت", "%s days and %s hours"),
    HOURS("%s ساعت", "%s hours"),
    MINUTES("%s دقیقه", "%s minutes"),
    INITIAL("اعتبار اولیه", "Initial allowance"),
    MONTHLY("اعتبار ماهانه", "Monthly allowance"),
    CREDITS("%s از %s اعتبار باقی‌مانده", "%s of %s credits remaining"),
    MONTH("ماه شمسی %s", "Jalali month %s"),
    PRO("پرو مادام‌العمر فعال است", "Lifetime Pro is active"),
    OWNER_PRO("دسترسی مالک پرو فعال است", "Owner Pro access is active"),
    SETUP_ERROR("ذخیره تنظیمات انجام نشد. دوباره تلاش کنید.", "Setup could not be saved. Please try again."),
    PRO_ACCESS("دسترسی نامحدود", "Unlimited access"),
    RECOVERY("وضعیت دسترسی قابل تأیید نیست", "Access status could not be verified"),
    RECOVERY_DETAIL("اطلاعات ذخیره‌شده نیاز به بررسی دارد. هیچ اعتباری بر اساس این وضعیت نمایش داده نمی‌شود.", "Stored access information needs recovery. Credit counts are unavailable."),
    TRIAL_ENDED("دوره آزمایشی پایان یافته است. قوانین اعتبار رایگان اکنون اعمال می‌شود.", "The trial has ended. Free allowance rules now apply."),
    INITIAL_END("اعتبار اولیه تمام شده است. اعتبار ماهانه اکنون اعمال می‌شود.", "The initial allowance is exhausted. The monthly allowance now applies."),
    INITIAL_DENIED("اعتبار اولیه کافی نیست.", "The initial allowance is insufficient."),
    MONTHLY_END("اعتبار این ماه تمام شده است. اعتبار در ماه شمسی بعدی بازنشانی می‌شود.", "This month’s credits are exhausted. Credits reset in the next Jalali month."),
    DENIED("اعتبار کافی برای ثبت وجود ندارد.", "There are insufficient credits for this operation."),
    RECOVERY_NOTICE("ثبت انجام نشد. وضعیت ذخیره‌سازی یا دسترسی نیاز به بررسی دارد.", "The operation could not be saved. Storage or access needs recovery."),
    PREVIEW("خرید در حال حاضر در دسترس نیست.", "Purchasing is not available yet."),
    BACK("بازگشت", "Back");

    fun localized(language: AppLanguage, vararg args: String): String {
        val template = if (language == AppLanguage.EN) en else fa
        return if (args.isEmpty()) template else String.format(java.util.Locale.US, template, *args)
    }
}
