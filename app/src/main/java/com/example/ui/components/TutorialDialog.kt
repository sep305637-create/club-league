package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class TutorialSectionItem(
  val title: String,
  val icon: ImageVector,
  val body: String,
)

private val FULL_TUTORIAL_SECTIONS = listOf(
  TutorialSectionItem(
    title = "۱. نحوه خرید و فروش بازیکن",
    icon = Icons.Rounded.SwapHoriz,
    body = "در بخش «انتقالات» تب «بازار»، تنها بازیکنان آزاد یا بازیکنان قرارگرفته در لیست فروش سایر باشگاه‌ها نمایش داده می‌شوند و می‌توانید با نام، کیفیت (OVR)، سن و بازه قیمت جست‌وجو کنید.\n" +
      "در بخش «بازیکنان» با زدن دکمه «فروش بازیکن» می‌توانید بر اساس کیفیت، شهرت و معروفیت بازیکن حداقل و حداکثر قیمت تعیین کرده و او را وارد لیست فروش کنید.\n" +
      "همچنین در تب «پیشنهاد» از میان ۷ لیگ و باشگاه‌های آن، بازیکن موردنظر را انتخاب کرده و پیشنهاد محرمانه بفرستید.",
  ),
  TutorialSectionItem(
    title = "۲. نحوه اجرای بازی و زمان‌بندی",
    icon = Icons.Rounded.SportsSoccer,
    body = "لیگ‌ها پس از رسیدن به حدنصاب حداقل ۱۱ مربی واقعی فعال می‌شوند و قرعه‌کشی مسابقات در جمعه ساعت ۰۰:۰۰ انجام شده و برنامه ۱۳ هفته از جمعه تا پنجشنبه دو هفته بعد به‌صورت خودکار ساخته می‌شود.\n" +
      "ساعت رسمی بازی‌های لیگ: جمعه ساعت ۱۴:۰۰، شنبه ساعت ۱۳:۰۰، یکشنبه ساعت ۱۲:۰۰، دوشنبه ساعت ۱۶:۰۰، سه‌شنبه ساعت ۱۷:۳۰، چهارشنبه ساعت ۲۰:۰۰ و پنجشنبه ساعت ۲۱:۰۰؛ بازی‌های دوستانه ساعت ۱۹:۰۰ و مسابقات سوپرکاپ ساعت ۲۲:۰۰ آغاز می‌شوند و پس از شروع هر مسابقه، به مدت ۳ دقیقه در حال اجرا مانده و پس از ۳ دقیقه نتیجه و گزارش کامل بازی نمایش داده می‌شود.",
  ),
  TutorialSectionItem(
    title = "۳. نحوه انتخاب ترکیب، آرایش، تاکتیک و استراتژی",
    icon = Icons.Rounded.Tune,
    body = "در بخش «ترکیب»، همیشه زمین اصلی در سمت راست و نیمکت در سمت چپ قرار دارد و ۷ آرایش، ۱۰ تاکتیک و ۵ استراتژی مستقل در دسترس شماست.\n" +
      "با لمس هر بازیکن روی نیمکت و زمین به‌راحتی جایگزین کنید (بدون امکان تکرار بازیکن). دروازه‌بان با رنگ مشکی، مدافع زرد، هافبک آبی و مهاجم قرمز مشخص شده است.",
  ),
  TutorialSectionItem(
    title = "۴. نحوه استفاده از چت و مدیریت ارتباطات",
    icon = Icons.Rounded.Forum,
    body = "در بخش «چت و دوستان» می‌توانید در سالن عمومی گفت‌وگو کنید، با مربیان دیگر پیام خصوصی متنی ردوبدل کنید، آن‌ها را دنبال یا در پروفایل باشگاه‌شان «درخواست دوستی» و «پیشنهاد بازی دوستانه» بفرستید.",
  ),
  TutorialSectionItem(
    title = "۵. نحوه امتیازگیری و رده‌بندی در لیگ",
    icon = Icons.Rounded.Leaderboard,
    body = "هر پیروزی ۳ امتیاز، تساوی ۱ امتیاز و شکست ۰ امتیاز دارد. رده‌بندی بر اساس امتیاز، تفاضل گل و گل زده محاسبه می‌شود.\n" +
      "در صفحه «جدول» علاوه بر جدول ۱۴ تیمه، «بازی‌ها و نتایج» هفته اول تا سیزدهم، «جدول آقای گل‌ها» و «جدول بهترین پاسورها» را نیز مشاهده می‌کنید.",
  ),
  TutorialSectionItem(
    title = "۶. سیستم دوارزی (FC Coin و الماس) و داشبورد مالی",
    icon = Icons.Rounded.MonetizationOn,
    body = "FC Coin واحد سکه اصلی باشگاه برای تمرین، تمدید قرارداد، خرید بازیکن، حقوق و ارتقای ورزشگاه است. الماس ارز ویژه برای ارتقای سطح ۵ باشگاه تمرینی و خرید سریع‌تر ستاره‌های بالای ۸۵ است (ستاره‌ها با FC Coin بالا نیز قابل خرید هستند).\n" +
      "در «داشبورد مالی» تمام درآمدها، هزینه‌ها و سود و زیان خالص سکه و الماس ثبت می‌شوند.",
  ),
  TutorialSectionItem(
    title = "۷. تمرین بازیکن‌محور، ۵ سطح باشگاه تمرینی و ۱۲ مربی تمرین",
    icon = Icons.Rounded.Dashboard,
    body = "• با لمس هر بازیکن در صفحه «بازیکنان»، صفحه تمرین و ۱۲ ویژگی اعشاری او باز می‌شود و پیش از تایید، هزینه دقیق FC Coin نمایش داده می‌شود.\n" +
      "• از سن ۳۵ سالگی به بعد تمرین با هدف رشد غیرفعال است، اما بازیکن در مسابقات قابل استفاده است.\n" +
      "• در بخش «مربیان تمرین» ۱۲ مربی ثابت با اورال ۵۲ تا ۹۶ را بخرید، مقایسه، جابه‌جا یا اخراج کنید.",
  ),
  TutorialSectionItem(
    title = "۸. قوانین و محدودیت‌های بازی",
    icon = Icons.Rounded.Gavel,
    body = "• هر حساب گوگل هم‌زمان فقط روی یک دستگاه فعال مجاز است.\n" +
      "• حداکثر ظرفیت ترکیب ۲۰ بازیکن است و کارمزد پیشنهادهای محرمانه نقل‌وانتقالات ۵٪ است.\n" +
      "• بازیکن خریداری‌شده تا پنجره بعدی قابل فروش مجدد نیست.\n" +
      "• رعایت ادب در چت و دیدگاه‌ها الزامی است؛ استفاده از الفاظ نامناسب منجر به ۲۴ ساعت محدودیت می‌شود.",
  ),
)

@Composable
fun TutorialGuideDialog(
  onDismiss: () -> Unit,
) {
  var expandedIndex by remember { mutableIntStateOf(0) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    icon = {
      Icon(
        Icons.Rounded.Lightbulb,
        contentDescription = "آموزش کلاب لیگ",
        tint = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.size(30.dp),
      )
    },
    title = {
      Text(
        "راهنمای جامع کلاب لیگ",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 460.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FULL_TUTORIAL_SECTIONS.forEachIndexed { idx, item ->
          val expanded = expandedIndex == idx
          Surface(
            onClick = { expandedIndex = if (expanded) -1 else idx },
            shape = RoundedCornerShape(14.dp),
            color =
              if (expanded) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
              else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(
              1.dp,
              if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
            ),
            modifier = Modifier.fillMaxWidth().testTag("tutorial_section_$idx"),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  item.icon,
                  contentDescription = item.title,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text = item.title,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.weight(1f),
                )
                Icon(
                  imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                  contentDescription = if (expanded) "بستن" else "باز کردن",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (expanded) {
                Text(
                  text = item.body,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp).testTag("close_tutorial_dialog_btn"),
      ) {
        Text("متوجه شدم")
      }
    },
  )
}
