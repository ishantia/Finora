package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CurrencyUnit
import com.example.ui.components.InlineDeveloperCreditFooter
import com.example.ui.theme.LocalFinanceColors
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.util.ProText
import com.example.util.formatLocalizedDigits
import com.example.util.localizedLabel
import kotlinx.coroutines.launch

/**
 * Login-free interactive onboarding & tutorial walkthrough for Finora.
 * Replaces Google Sign-In so users can start immediately offline without VPN or account barriers.
 */
@Composable
fun OnboardingTutorialScreen(
    selectedLanguage: AppLanguage,
    selectedCurrency: CurrencyUnit,
    initialDisplayName: String,
    isReplayFromSettings: Boolean = false,
    setupError: Boolean = false,
    onLanguageSelected: (AppLanguage) -> Unit,
    onCurrencySelected: (CurrencyUnit) -> Unit,
    onComplete: (displayName: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val financeColors = LocalFinanceColors.current
    val isEn = language == AppLanguage.EN

    val totalPages = 4
    val pagerState = rememberPagerState(pageCount = { totalPages })
    val scope = rememberCoroutineScope()
    var displayNameInput by remember(initialDisplayName) { mutableStateOf(initialDisplayName) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Step Badge & Skip/Close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    val stepNum = formatLocalizedDigits((pagerState.currentPage + 1).toString(), language)
                    val totalNum = formatLocalizedDigits(totalPages.toString(), language)
                    Text(
                        text = if (isEn) "Step $stepNum of $totalNum" else "گام $stepNum از $totalNum",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                TextButton(
                    onClick = { onComplete(displayNameInput.trim()) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tutorial_skip_button")
                ) {
                    Text(
                        text = if (isReplayFromSettings) {
                            if (isEn) "Close" else "بستن"
                        } else {
                            if (isEn) "Skip" else "رد کردن"
                        },
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Interactive Horizontal Pager
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (setupError) {
                        Text(
                            ProText.SETUP_ERROR.localized(language),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    when (page) {
                        0 -> WelcomeAndQuickSetupSlide(
                            selectedLanguage = selectedLanguage,
                            selectedCurrency = selectedCurrency,
                            displayName = displayNameInput,
                            onDisplayNameChange = { displayNameInput = it.take(60) },
                            onLanguageSelected = onLanguageSelected,
                            onCurrencySelected = onCurrencySelected,
                            isReplayFromSettings = isReplayFromSettings,
                            brandName = strings.brandName,
                            heroStart = financeColors.heroStart,
                            heroMid = financeColors.heroMid,
                            heroEnd = financeColors.heroEnd,
                            heroGold = financeColors.heroGold
                        )

                        1 -> TutorialFeatureSlide(
                            badgeIcon = Icons.Rounded.AddCircleOutline,
                            accentColor = financeColors.income,
                            title = if (isEn) "Fast Expense Tracking & Bank SMS" else "ثبت سریع دخل‌وخرج و پیامک بانک",
                            subtitle = if (isEn) {
                                "Record everyday spending in seconds or let Finora detect bank transactions automatically."
                            } else {
                                "در چند ثانیه تراکنش‌ها را ثبت کنید یا اجازه دهید پیامک بانک‌ها به‌صورت خودکار وارد شوند."
                            },
                            items = listOf(
                                TutorialStepSpec(
                                    icon = Icons.Rounded.AddCircleOutline,
                                    title = if (isEn) "1-Tap Income, Expense & Transfers" else "ثبت سریع هزینه، درآمد و انتقال وجه",
                                    body = if (isEn) {
                                        "Tap the + button anytime to log a transaction, pick a Jalali date, and optionally attach a receipt photo without gallery permissions."
                                    } else {
                                        "با دکمه + در پایین صفحه، مبلغ و تاریخ شمسی را وارد کنید و در صورت نیاز عکس رسید یا فاکتور را (بدون نیاز به دسترسی کل گالری) پیوست کنید."
                                    }
                                ),
                                TutorialStepSpec(
                                    icon = Icons.Rounded.Sms,
                                    title = if (isEn) "Automatic Iranian Bank SMS Tracking" else "ثبت خودکار از پیامک بانک‌های ایرانی",
                                    body = if (isEn) {
                                        "Go to Settings → Bank SMS Tracking, pick your bank (BluBank, Mellat, Melli, Saman, etc.) so deposits and withdrawals log automatically."
                                    } else {
                                        "در بخش تنظیمات سرشماره بانک خود (بلوبانک، ملت، ملی، سامان، پاسارگاد و...) را اضافه کنید تا واریز و برداشت‌ها خودکار ثبت و از ریال به تومان تبدیل شوند."
                                    }
                                ),
                                TutorialStepSpec(
                                    icon = Icons.Rounded.Category,
                                    title = if (isEn) "Custom Categories & Multiple Wallets" else "دسته‌بندی دلخواه و چند کارت بانکی",
                                    body = if (isEn) {
                                        "Manage separate bank cards and cash wallets, and create your own custom categories with personalized icons and colors."
                                    } else {
                                        "کارت‌های بانکی و کیف‌پول نقدی خود را جداگانه مدیریت کنید و برای مخارج خاص خودتان دسته‌بندی با آیکون و رنگ اختصاصی بسازید."
                                    }
                                )
                            )
                        )

                        2 -> TutorialFeatureSlide(
                            badgeIcon = Icons.Rounded.PieChart,
                            accentColor = MaterialTheme.colorScheme.primary,
                            title = if (isEn) "Budgets, Charts & Smart Tools" else "بودجه، نمودارها و ابزارهای پیشرفته",
                            subtitle = if (isEn) {
                                "Everything you need to control monthly spending, loans, gold/FX investments, and group trips."
                            } else {
                                "تمام ابزارهایی که برای کنترل بودجه ماهانه، اقساط، دارایی‌های طلا و ارز و سفرهای گروهی نیاز دارید."
                            },
                            items = listOf(
                                TutorialStepSpec(
                                    icon = Icons.Rounded.PieChart,
                                    title = if (isEn) "Monthly Budget Caps & Interactive Charts" else "سقف بودجه ماهانه و نمودارهای تحلیلی",
                                    body = if (isEn) {
                                        "Set an overall monthly limit or category budgets to receive alerts before overspending, and tap pie slices to drill down."
                                    } else {
                                        "برای کل ماه یا هر دسته‌بندی سقف بودجه تعیین کنید تا پیش از تمام شدن بودجه هشدار بگیرید و سهم هر خرج را روی نمودار دایره‌ای ببینید."
                                    }
                                ),
                                TutorialStepSpec(
                                    icon = Icons.Rounded.Receipt,
                                    title = if (isEn) "Debts, Installments, Checks & Recurring" else "اقساط وام، چک‌ها و تراکنش تکرارشونده",
                                    body = if (isEn) {
                                        "Track loan installments and checks with due-date reminders, and schedule monthly rent or salary to record automatically."
                                    } else {
                                        "سررسید چک‌ها و اقساط وام را با یادآور اعلان پیگیری کنید و هزینه‌های ثابت ماهانه مثل اجاره و اشتراک را خودکار ثبت کنید."
                                    }
                                ),
                                TutorialStepSpec(
                                    icon = Icons.Rounded.TrendingUp,
                                    title = if (isEn) "Gold/FX Portfolio & Trip Split Bill" else "سبد طلا و ارز + ماشین‌حساب دُنگ سفر",
                                    body = if (isEn) {
                                        "Track gold, coins, and FX with live profit/loss, and split group trip expenses with the fewest transfers possible."
                                    } else {
                                        "دارایی‌های طلا، سکه و دلار را با محاسبه سود و ارزش خالص واقعی ببینید و دُنگ سفرهای گروهی را با کمترین کارت‌به‌کارت تسویه کنید."
                                    }
                                )
                            )
                        )

                        else -> TutorialFeatureSlide(
                            badgeIcon = Icons.Rounded.Lock,
                            accentColor = financeColors.heroGold,
                            title = if (isEn) "Security, Widget & Safe Backups" else "امنیت، ویجت صفحه اصلی و بکاپ خودکار",
                            subtitle = if (isEn) {
                                "100% private on your phone—no VPN, no forced login, and full control over your backups."
                            } else {
                                "اطلاعات شما کاملاً خصوصی روی گوشی ذخیره می‌شود؛ بدون نیاز به ورود یا فیلترشکن و با خیال راحت از بکاپ."
                            },
                            items = listOf(
                                TutorialStepSpec(
                                    icon = Icons.Rounded.Lock,
                                    title = if (isEn) "4-Digit PIN, Fingerprint & Privacy Mode" else "قفل ۴ رقمی، اثر انگشت و حالت حریم خصوصی",
                                    body = if (isEn) {
                                        "Enable App Lock in Settings to protect your ledger with PIN or biometrics, and hide balances on screen anytime."
                                    } else {
                                        "از تنظیمات قفل امنیتی با رمز ۴ رقمی و اثر انگشت / تشخیص چهره را فعال کنید و با یک لمس تمام مبالغ را در جمع مخفی کنید."
                                    }
                                ),
                                TutorialStepSpec(
                                    icon = Icons.Rounded.Widgets,
                                    title = if (isEn) "Live Home Screen Widget" else "ویجت زنده روی صفحه اصلی گوشی",
                                    body = if (isEn) {
                                        "Long-press your home screen → Widgets → Finora to view live balances and add an expense in 1 tap."
                                    } else {
                                        "روی صفحه اصلی گوشی نگه دارید ← ویجت‌ها (Widgets) ← فینورا را اضافه کنید تا موجودی و دکمه «+ ثبت هزینه» همیشه دم دست باشد."
                                    }
                                ),
                                TutorialStepSpec(
                                    icon = Icons.Rounded.Backup,
                                    title = if (isEn) "Automatic Midnight Backup & Excel CSV" else "بکاپ خودکار شبانه و خروجی اکسل (CSV)",
                                    body = if (isEn) {
                                        "Keep a daily backup file in your device storage or Google Drive folder via Android's file picker, and export CSV anytime."
                                    } else {
                                        "از بخش تنظیمات می‌توانید بکاپ خودکار شبانه روی حافظه گوشی یا گوگل درایو بسازید، بازیابی کنید و خروجی CSV برای اکسل بگیرید."
                                    }
                                )
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Page indicator dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(totalPages) { index ->
                    val isSelected = pagerState.currentPage == index
                    val width by animateDpAsState(
                        targetValue = if (isSelected) 26.dp else 8.dp,
                        label = "dot_width"
                    )
                    val color by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                        label = "dot_color"
                    )
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(color)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Navigation Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (pagerState.currentPage > 0) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(0.38f)
                            .heightIn(min = 52.dp)
                            .testTag("tutorial_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isEn) "Back" else "قبلی",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val isLastPage = pagerState.currentPage == totalPages - 1
                Button(
                    onClick = {
                        if (isLastPage) {
                            onComplete(displayNameInput.trim())
                        } else {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        }
                    },
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(if (pagerState.currentPage > 0) 0.62f else 1f)
                        .heightIn(min = 52.dp)
                        .testTag(if (isLastPage) "tutorial_start_button" else "tutorial_next_button")
                ) {
                    Text(
                        text = if (isLastPage) {
                            if (isReplayFromSettings) {
                                if (isEn) "Got It!" else "متوجه شدم، بازگشت به برنامه"
                            } else {
                                if (isEn) "Start Using Finora" else "شروع کار با فینورا"
                            }
                        } else {
                            if (isEn) "Next" else "مرحله بعد"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = if (isLastPage) Icons.Rounded.CheckCircle else Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            InlineDeveloperCreditFooter()
        }
    }
}

@Composable
private fun WelcomeAndQuickSetupSlide(
    selectedLanguage: AppLanguage,
    selectedCurrency: CurrencyUnit,
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onCurrencySelected: (CurrencyUnit) -> Unit,
    isReplayFromSettings: Boolean,
    brandName: String,
    heroStart: Color,
    heroMid: Color,
    heroEnd: Color,
    heroGold: Color
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN

    // Finora Hero Showcase Card
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(1.dp, heroGold.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(heroStart, heroMid, heroEnd)))
                .padding(horizontal = 20.dp, vertical = 22.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(id = R.drawable.ic_finora_logo),
                    contentDescription = brandName,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(22.dp)),
                    contentScale = ContentScale.Fit
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (isEn) "Welcome to $brandName" else "به $brandName خوش آمدید",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isEn) {
                        "Your smart personal finance manager — 100% offline-ready, private, and no sign-in required."
                    } else {
                        "مدیریت هوشمند دخل‌وخرج، بودجه، اقساط و دارایی — کاملاً آفلاین، امن و بدون نیاز به ثبت‌نام یا فیلترشکن."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.86f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    if (!isReplayFromSettings) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("onboarding_trial_intro")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(ProText.TRIAL_INTRO_TITLE.localized(language), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(ProText.TRIAL_INTRO_ACCESS.localized(language), style = MaterialTheme.typography.bodyMedium)
                Text(ProText.TRIAL_INTRO_PAYMENT.localized(language), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    // Quick Setup Card (Language, Currency, Optional Name)
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_setup_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isEn) "Quick Personal Setup" else "تنظیمات اولیه سریع",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            if (!isReplayFromSettings) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = onDisplayNameChange,
                    label = { Text(if (isEn) "Your name (optional)" else "نام شما برای خوش‌آمدگویی (اختیاری)") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.PersonOutline,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_display_name_input")
                )
            }

            // Language selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isEn) "Language" else "زبان برنامه",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = selectedLanguage == lang,
                            onClick = { onLanguageSelected(lang) },
                            label = { Text(lang.nativeLabel) },
                            modifier = Modifier.testTag("onboarding_lang_${lang.code}")
                        )
                    }
                }
            }

            // Currency selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AttachMoney,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isEn) "Primary Currency" else "واحد پول اصلی",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CurrencyUnit.entries) { unit ->
                        FilterChip(
                            selected = selectedCurrency == unit,
                            onClick = { onCurrencySelected(unit) },
                            label = { Text(unit.localizedLabel(language)) },
                            modifier = Modifier.testTag("onboarding_currency_${unit.raw}")
                        )
                    }
                }
            }
        }
    }

    // Quick Benefit Pill
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AccountBalanceWallet,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = if (isEn) {
                    "Swipe to see a 30-second tour of how Finora works — or tap Skip to dive right in."
                } else {
                    "صفحات بعدی را ورق بزنید تا در ۳۰ ثانیه با روش کار فینورا آشنا شوید، یا هر زمان خواستید مستقیم وارد برنامه شوید."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private data class TutorialStepSpec(
    val icon: ImageVector,
    val title: String,
    val body: String
)

@Composable
private fun TutorialFeatureSlide(
    badgeIcon: ImageVector,
    accentColor: Color,
    title: String,
    subtitle: String,
    items: List<TutorialStepSpec>
) {
    // Header Banner
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = accentColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }

    // Step Cards
    items.forEach { step ->
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = step.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = step.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
