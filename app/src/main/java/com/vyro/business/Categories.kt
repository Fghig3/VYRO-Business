package com.vyro.business

import org.json.JSONArray
import org.json.JSONObject

enum class AttrType { TEXT, NUMBER, SELECT, MULTI, BOOL }

/** یک ویژگی مخصوص دسته‌بندی (مثلاً «سایز» برای پوشاک) */
data class AttrDef(
    val key: String,
    val label: String,
    val type: AttrType,
    val options: List<String> = emptyList(),
    val hint: String = "",
    val unit: String = ""
)

data class BizCategory(
    val key: String,
    val label: String,
    val icon: VI,
    val attrs: List<AttrDef>,
    val skuLabel: String = "کد محصول"
)

private val yesNo = listOf("دارد", "ندارد")
private val conditions = listOf("نو", "آکبند", "در حد نو", "کارکرده")

val BizCategories: List<BizCategory> = listOf(
    BizCategory(
        "fashion", "پوشاک و مد", VI.Shirt,
        listOf(
            AttrDef("gender", "مناسب برای", AttrType.SELECT, listOf("زنانه", "مردانه", "بچگانه", "یونیسکس")),
            AttrDef("sizes", "سایزهای موجود", AttrType.MULTI, listOf("XS", "S", "M", "L", "XL", "XXL", "3XL", "فری سایز", "۳۶", "۳۷", "۳۸", "۳۹", "۴۰", "۴۱", "۴۲", "۴۳", "۴۴", "۴۵")),
            AttrDef("colors", "رنگ‌های موجود", AttrType.MULTI, listOf("مشکی", "سفید", "طوسی", "قرمز", "آبی", "سرمه‌ای", "سبز", "زرد", "صورتی", "بنفش", "قهوه‌ای", "کرم", "نارنجی")),
            AttrDef("material", "جنس", AttrType.TEXT, hint = "مثلاً نخی، چرم طبیعی"),
            AttrDef("brand", "برند", AttrType.TEXT),
            AttrDef("season", "فصل", AttrType.SELECT, listOf("بهار و تابستان", "پاییز و زمستان", "چهارفصل")),
            AttrDef("origin", "ساخت", AttrType.SELECT, listOf("ایران", "ترکیه", "چین", "اروپا", "سایر")),
            AttrDef("condition", "وضعیت", AttrType.SELECT, listOf("نو", "استوک"))
        )
    ),
    BizCategory(
        "digital", "موبایل و لوازم دیجیتال", VI.Mobile,
        listOf(
            AttrDef("brand", "برند", AttrType.TEXT, hint = "مثلاً سامسونگ، اپل"),
            AttrDef("model", "مدل", AttrType.TEXT),
            AttrDef("storage", "حافظه داخلی", AttrType.SELECT, listOf("۳۲ گیگابایت", "۶۴ گیگابایت", "۱۲۸ گیگابایت", "۲۵۶ گیگابایت", "۵۱۲ گیگابایت", "۱ ترابایت")),
            AttrDef("ram", "رم", AttrType.SELECT, listOf("۲ گیگابایت", "۴ گیگابایت", "۶ گیگابایت", "۸ گیگابایت", "۱۲ گیگابایت", "۱۶ گیگابایت")),
            AttrDef("colors", "رنگ‌ها", AttrType.MULTI, listOf("مشکی", "سفید", "نقره‌ای", "طلایی", "آبی", "سبز", "قرمز", "بنفش", "طوسی")),
            AttrDef("condition", "وضعیت", AttrType.SELECT, listOf("آکبند", "نو", "در حد نو", "کارکرده")),
            AttrDef("warranty", "گارانتی", AttrType.SELECT, listOf("ندارد", "گارانتی فروشگاه", "گارانتی شرکتی", "رجیستر شده")),
            AttrDef("warranty_months", "مدت گارانتی", AttrType.NUMBER, hint = "مثلاً ۱۸", unit = "ماه"),
            AttrDef("box", "لوازم همراه", AttrType.TEXT, hint = "شارژر، کابل، قاب…")
        )
    ),
    BizCategory(
        "food", "خوراکی و رستوران", VI.Coffee,
        listOf(
            AttrDef("food_type", "نوع", AttrType.SELECT, listOf("غذای آماده", "شیرینی و دسر", "نان و کیک", "خشکبار و آجیل", "لبنیات", "نوشیدنی", "مواد اولیه", "سایر")),
            AttrDef("weight", "وزن / حجم", AttrType.TEXT, hint = "مثلاً ۵۰۰ گرم"),
            AttrDef("ingredients", "مواد تشکیل‌دهنده", AttrType.TEXT),
            AttrDef("shelf_life", "ماندگاری", AttrType.TEXT, hint = "مثلاً ۳ روز در یخچال"),
            AttrDef("prep_time", "زمان آماده‌سازی", AttrType.NUMBER, unit = "دقیقه"),
            AttrDef("delivery", "نحوه‌ی ارسال", AttrType.MULTI, listOf("پیک", "حضوری", "ارسال پستی")),
            AttrDef("fresh", "تازه و روزانه", AttrType.BOOL),
            AttrDef("healthy_license", "مجوز بهداشت", AttrType.BOOL)
        )
    ),
    BizCategory(
        "home", "لوازم خانگی و دکوراسیون", VI.Home,
        listOf(
            AttrDef("brand", "برند", AttrType.TEXT),
            AttrDef("model", "مدل", AttrType.TEXT),
            AttrDef("material", "جنس", AttrType.TEXT),
            AttrDef("dimensions", "ابعاد", AttrType.TEXT, hint = "طول × عرض × ارتفاع به سانتی‌متر"),
            AttrDef("colors", "رنگ‌ها", AttrType.MULTI, listOf("مشکی", "سفید", "طوسی", "قهوه‌ای", "کرم", "سبز", "آبی", "قرمز", "چوبی")),
            AttrDef("power", "توان مصرفی", AttrType.NUMBER, unit = "وات"),
            AttrDef("warranty", "گارانتی", AttrType.SELECT, listOf("ندارد", "گارانتی فروشگاه", "گارانتی شرکتی")),
            AttrDef("origin", "کشور سازنده", AttrType.TEXT),
            AttrDef("condition", "وضعیت", AttrType.SELECT, conditions)
        )
    ),
    BizCategory(
        "beauty", "زیبایی و سلامت", VI.Heart,
        listOf(
            AttrDef("brand", "برند", AttrType.TEXT),
            AttrDef("volume", "حجم / وزن", AttrType.TEXT, hint = "مثلاً ۵۰ میلی‌لیتر"),
            AttrDef("skin_type", "مناسب برای", AttrType.MULTI, listOf("پوست خشک", "پوست چرب", "پوست مختلط", "پوست حساس", "همه‌ی پوست‌ها", "مو", "بدن")),
            AttrDef("expiry", "تاریخ انقضا", AttrType.TEXT, hint = "مثلاً ۱۴۰۷/۰۵"),
            AttrDef("origin", "کشور سازنده", AttrType.TEXT),
            AttrDef("authentic", "اصالت کالا", AttrType.BOOL),
            AttrDef("license", "مجوز بهداشت", AttrType.BOOL)
        )
    ),
    BizCategory(
        "books", "کتاب و لوازم‌التحریر", VI.Book,
        listOf(
            AttrDef("author", "نویسنده", AttrType.TEXT),
            AttrDef("translator", "مترجم", AttrType.TEXT),
            AttrDef("publisher", "ناشر", AttrType.TEXT),
            AttrDef("pages", "تعداد صفحه", AttrType.NUMBER),
            AttrDef("year", "سال انتشار", AttrType.NUMBER),
            AttrDef("language", "زبان", AttrType.SELECT, listOf("فارسی", "انگلیسی", "عربی", "سایر")),
            AttrDef("cover", "جلد", AttrType.SELECT, listOf("شومیز", "گالینگور", "زرکوب", "الکترونیکی")),
            AttrDef("isbn", "شابک", AttrType.TEXT),
            AttrDef("condition", "وضعیت", AttrType.SELECT, listOf("نو", "دست‌دوم"))
        ),
        skuLabel = "کد کتاب"
    ),
    BizCategory(
        "services", "خدمات", VI.Tool,
        listOf(
            AttrDef("service_type", "نوع خدمت", AttrType.TEXT, hint = "مثلاً نقاشی ساختمان"),
            AttrDef("mode", "نحوه‌ی ارائه", AttrType.MULTI, listOf("حضوری", "آنلاین", "در محل مشتری")),
            AttrDef("duration", "مدت انجام", AttrType.TEXT, hint = "مثلاً ۲ ساعت"),
            AttrDef("area_served", "محدوده‌ی خدمت‌دهی", AttrType.TEXT, hint = "مثلاً شمال تهران"),
            AttrDef("experience", "سابقه‌ی کار", AttrType.NUMBER, unit = "سال"),
            AttrDef("prepay", "پیش‌پرداخت لازم است", AttrType.BOOL),
            AttrDef("guarantee", "ضمانت کار", AttrType.TEXT, hint = "مثلاً ۶ ماه ضمانت"),
            AttrDef("booking", "نیاز به رزرو قبلی", AttrType.BOOL)
        ),
        skuLabel = "کد خدمت"
    ),
    BizCategory(
        "handmade", "صنایع‌دستی و هنری", VI.Feather,
        listOf(
            AttrDef("material", "جنس", AttrType.TEXT),
            AttrDef("dimensions", "ابعاد", AttrType.TEXT),
            AttrDef("production_time", "زمان ساخت", AttrType.TEXT, hint = "مثلاً ۳ روز کاری"),
            AttrDef("customizable", "سفارشی‌سازی", AttrType.BOOL),
            AttrDef("technique", "تکنیک", AttrType.TEXT, hint = "مثلاً خراطی، بافت، نقاشی"),
            AttrDef("origin", "شهر یا منطقه‌ی ساخت", AttrType.TEXT),
            AttrDef("gift_pack", "بسته‌بندی هدیه", AttrType.BOOL)
        )
    ),
    BizCategory(
        "other", "سایر", VI.Tag,
        listOf(
            AttrDef("brand", "برند", AttrType.TEXT),
            AttrDef("model", "مدل", AttrType.TEXT),
            AttrDef("colors", "رنگ‌ها", AttrType.MULTI, listOf("مشکی", "سفید", "طوسی", "قرمز", "آبی", "سبز", "زرد", "قهوه‌ای")),
            AttrDef("condition", "وضعیت", AttrType.SELECT, conditions),
            AttrDef("warranty", "گارانتی", AttrType.SELECT, yesNo),
            AttrDef("origin", "کشور سازنده", AttrType.TEXT)
        )
    )
)

fun categoryOf(key: String?): BizCategory = BizCategories.firstOrNull { it.key == key } ?: BizCategories.last()

fun availabilityLabel(v: String): String = when (v) {
    "out_of_stock" -> "ناموجود"
    "preorder" -> "پیش‌سفارش"
    else -> "موجود"
}

/** مقدار یک ویژگی را برای نمایش در صفحه‌ی محصول متن می‌کند؛ اگر خالی بود null */
fun attrDisplay(def: AttrDef, attrs: JSONObject): String? {
    if (!attrs.has(def.key) || attrs.isNull(def.key)) return null
    return when (def.type) {
        AttrType.MULTI -> {
            val arr = attrs.optJSONArray(def.key) ?: return null
            val items = (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
            if (items.isEmpty()) null else items.joinToString("، ")
        }
        AttrType.BOOL -> if (attrs.optBoolean(def.key, false)) "دارد" else "ندارد"
        AttrType.NUMBER -> {
            val n = attrs.opt(def.key)?.toString() ?: return null
            if (n.isBlank()) null else (n.fa() + if (def.unit.isNotBlank()) " ${def.unit}" else "")
        }
        else -> attrs.optString(def.key, "").ifBlank { null }
    }
}

fun jsonArrayOf(items: Collection<String>): JSONArray = JSONArray().also { a -> items.forEach { a.put(it) } }
