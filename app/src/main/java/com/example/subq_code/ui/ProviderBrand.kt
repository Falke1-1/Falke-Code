package com.example.subq_code.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.subq_code.R
import com.example.subq_code.data.KosarevaCloud
import com.example.subq_code.data.ProviderProfile
import java.util.concurrent.ConcurrentHashMap

// ---------------------------------------------------------------------------
// Официальные брендовые цвета и векторные знаки провайдеров.
//
// Источники (скачаны curl-ом с официальных доменов):
// - OpenRouter: https://openrouter.ai/brand/v2/openrouter-dark.svg
//   (знак #C8FF00, viewBox 0 0 1607.7629 293.71975)
// - SubQ: https://subq.ai/site/brand/symbol-color.svg
//   (5 квадратов 143.13×143.13 в viewBox 600×600)
// - Polza.ai: https://polza.ai/favicon.svg
//   (9 контуров знака #B2F72A в viewBox 0 0 120 120)
// - Kosareva Cloud: https://kosareva.cloud/logo.svg
//   (сверено с https://kosareva.cloud/favicon.svg; 3 контура знака #14B8A6)
// - Custom: собственный минималистичный терминал «>_».
//
// Path-объекты логотипов разбираются один раз и кэшируются через remember
// в ProviderBrandIcon; в Canvas-лямбде нет создания Path / Brush / Paint.
// ---------------------------------------------------------------------------

/** Официальный лайм OpenRouter из их SVG-логотипа. */
val OpenRouterLime = Color(0xFFC8FF00)

/** Официальный лайм Polza.ai из их SVG-логотипа. */
val PolzaLime = Color(0xFFB2F72A)

/** Официальная палитра пиксельного знака SubQ (Subquadratic). */
val SubQYellow = Color(0xFFFEE235)
val SubQBlue = Color(0xFF2F499E)
val SubQOrange = Color(0xFFEA5324)
val SubQGreenOfficial = Color(0xFF3F7D3C)
val SubQGray = Color(0xFF888888)

/** Стальной/голубой акцент собственного знака Custom. */
val CustomSteel = Color(0xFF5B8DEF)
val CustomIce = Color(0xFF93C5FD)

/** Официальная палитра RouterAI: --ra-brand #2d67f6, dark accent #60a5fa. */
val RouterAiBlue = Color(0xFF2D67F6)
val RouterAiLightBlue = Color(0xFF60A5FA)

/** Официальный бирюзовый знак Kosareva Cloud из https://kosareva.cloud/logo.svg. */
val KosarevaTeal = Color(0xFF14B8A6)
val KosarevaMint = Color(0xFF2BD3C0)

/** Брендовая палитра и подпись провайдера для карточки в настройках. */
@Immutable
data class ProviderBrand(
    val accent: Color,
    val secondary: Color,
    val tagline: String,
    val endpoint: String,
    val badgeColor: Color,
    val secondaryName: String? = null
)

private val BrandCache = ConcurrentHashMap<ProviderProfile, ProviderBrand>()

fun ProviderProfile.brand(): ProviderBrand = BrandCache.computeIfAbsent(this) { provider ->
    when (provider) {
    ProviderProfile.OPENROUTER -> ProviderBrand(
        accent = OpenRouterLime,
        secondary = Color(0xFFB4F000),
        tagline = "Бесплатные :free модели и 400+ нейросетей в одном ключе",
        endpoint = "openrouter.ai/api/v1",
        badgeColor = Color(0xFF0E140A)
    )

    ProviderProfile.SUBQ -> ProviderBrand(
        accent = SubQYellow,
        secondary = SubQBlue,
        tagline = "4M контекст · Savant 1.5 / 1.4",
        endpoint = "api.subq.ai/v1",
        badgeColor = Color(0xFF111319),
        secondaryName = "Subquadratic"
    )

    ProviderProfile.POLZA -> ProviderBrand(
        accent = PolzaLime,
        secondary = Color(0xFFF4F1EC),
        tagline = "Оплата в рублях · единый шлюз",
        endpoint = "api.polza.ai/api/v1",
        badgeColor = Color(0xFF10140A)
    )

    ProviderProfile.ROUTERAI -> ProviderBrand(
        accent = RouterAiBlue,
        secondary = RouterAiLightBlue,
        tagline = "Оплата в рублях по СБП · модели с routerai.ru",
        endpoint = "routerai.ru/api/v1",
        badgeColor = Color(0xFF0B1220)
    )

    ProviderProfile.KOSAREVA -> ProviderBrand(
        accent = KosarevaTeal,
        secondary = KosarevaMint,
        tagline = KosarevaCloud.TAGLINE,
        endpoint = "kosareva.cloud",
        badgeColor = Color(0xFF08120F)
    )

    ProviderProfile.CUSTOM -> ProviderBrand(
        accent = CustomSteel,
        secondary = CustomIce,
        tagline = "Любой OpenAI-совместимый URL / локальный сервер",
        endpoint = "свой endpoint",
        badgeColor = Color(0xFF0C1320),
        secondaryName = "Свой API"
    )
    }
}

// ---------------- Официальные SVG-контуры ----------------

/** Знак OpenRouter (только глиф, без текстовой части логотипа). */
private const val OPENROUTER_GLYPH_PATH =
    "M303.9475,17.19926c42.79734,0,77.48933,34.69327,77.48933,77.48933s-34.69199,77.48933-77.48933,77.48933l76.86166,76.86244c9.76367,9.76313,2.84903,26.45667-10.95697,26.45667h-220.88335c-71.32686,0-129.14889-57.82202-129.14889-129.14889S77.64197,17.19926,148.96884,17.19926h154.97866ZM148.96884,68.85881c-42.79607,0-77.48933,34.69327-77.48933,77.48933s34.69327,77.48933,77.48933,77.48933,77.48933-34.69327,77.48933-77.48933-34.69327-77.48933-77.48933-77.48933Z"

/** 9 оригинальных контуров знака Polza.ai из favicon.svg (viewBox 120×120). */
private val POLZA_LOGO_PATHS = listOf(
    "M48.2197 0C45.4301 0 43.1688 2.26136 43.1688 5.05088V19.3733C43.1688 20.7546 43.7345 22.0756 44.7342 23.0288L56.515 34.2615C58.466 36.1217 61.5339 36.122 63.4852 34.2622L75.2712 23.0289C75.2968 23.0046 75.3221 22.9799 75.3471 22.9551C76.2999 22.0081 76.8373 20.719 76.8373 19.3727V19.3546V5.05088C76.8373 2.26135 74.576 0 71.7865 0H48.2197Z",
    "M9.24519 25.9059C7.27299 27.8781 7.27265 31.0755 9.24443 33.0481L19.3648 43.1728C20.3415 44.1499 21.6758 44.6843 23.0569 44.6515L39.3355 44.2651C42.0311 44.2011 44.2011 42.0311 44.2651 39.3355L44.6515 23.057C44.6843 21.6758 44.1499 20.3415 43.1728 19.3648L33.0482 9.24443C31.0756 7.27265 27.8781 7.27298 25.9059 9.24518L9.24519 25.9059Z",
    "M0 71.7864C0 74.5759 2.26136 76.8372 5.05088 76.8372H19.3728C20.7544 76.8372 22.0757 76.2713 23.029 75.2711L34.2622 63.4852C36.122 61.5339 36.1217 58.466 34.2615 56.515L23.0289 44.7342C22.0757 43.7345 20.7546 43.1688 19.3733 43.1688H5.05088C2.26135 43.1688 0 45.4301 0 48.2197V71.7864Z",
    "M25.9052 110.76C27.8776 112.732 31.076 112.733 33.0487 110.76L43.1736 100.635C44.1502 99.6584 44.6843 98.3245 44.6516 96.9437L44.2651 80.6645C44.2011 77.9689 42.0311 75.7989 39.3355 75.7349L23.0569 75.3485C21.6758 75.3157 20.3415 75.8501 19.3648 76.8272L9.24394 86.9523C7.27235 88.9248 7.27248 92.1219 9.24423 94.0941L25.9052 110.76Z",
    "M71.7865 120C74.576 120 76.8373 117.739 76.8373 114.949V100.627C76.8373 99.2456 76.2713 97.9243 75.2712 96.9711L63.4852 85.7378C61.5339 83.878 58.466 83.8783 56.515 85.7385L44.7342 96.9712C43.7345 97.9244 43.1688 99.2454 43.1688 100.627V114.949C43.1688 117.739 45.4301 120 48.2197 120H71.7865Z",
    "M110.76 94.0949C112.733 92.1224 112.733 88.9244 110.76 86.9519L100.635 76.8264C99.6584 75.8498 98.3245 75.3157 96.9437 75.3485L80.6645 75.7349C77.9689 75.7989 75.7989 77.9689 75.7349 80.6645L75.3484 96.9437C75.3157 98.3245 75.8498 99.6584 76.8264 100.635L86.9518 110.76C88.9243 112.733 92.1223 112.733 94.0948 110.76L110.76 94.0949Z",
    "M120 48.2197C120 45.4301 117.739 43.1688 114.949 43.1688H100.64H100.627C99.2832 43.1688 97.9968 43.7039 97.0504 44.6529C97.0237 44.6797 96.9973 44.7068 96.9711 44.7342L85.7385 56.515C83.8783 58.466 83.878 61.5339 85.7378 63.4852L96.971 75.2711C97.9243 76.2713 99.2456 76.8372 100.627 76.8372H114.949C117.739 76.8372 120 74.5759 120 71.7864V48.2197Z",
    "M44.7846 60.0214C44.7846 51.6064 51.6064 44.7846 60.0214 44.7846C68.4365 44.7846 75.2583 51.6064 75.2583 60.0214C75.2583 68.4365 68.4365 75.2583 60.0214 75.2583C51.6064 75.2583 44.7846 68.4365 44.7846 60.0214Z",
    "M76.8373 19.3546V19.3727C76.8373 20.719 76.2999 22.0081 75.3471 22.9551C75.3472 22.989 75.3477 23.023 75.3485 23.057L75.7349 39.3355C75.7989 42.0311 77.9689 44.2011 80.6645 44.2651L96.9437 44.6515C96.9793 44.6524 97.0149 44.6529 97.0504 44.6529C97.9968 43.7039 99.2832 43.1688 100.627 43.1688H100.64L110.76 33.0486C112.733 31.0759 112.732 27.8775 110.76 25.9051L94.0941 9.24421C92.1218 7.27248 88.9247 7.27236 86.9523 9.24395L76.8373 19.3546Z"
)

/** Официальный знак RouterAI (#2D67F6) из https://routerai.ru/icon.svg (viewBox 28×28). */
private const val ROUTERAI_GLYPH_PATH = "M27 13.777a4.291 4.291 0 0 0-2.64-3.961l-.398-.165.164-.4a4.29 4.29 0 0 0-5.602-5.6l-.397.163-.165-.397A4.294 4.294 0 0 0 14.332.79L14 .777a4.292 4.292 0 0 0-3.962 2.64l-.165.397-.397-.163a4.292 4.292 0 0 0-5.603 5.6l.165.4-.397.165A4.291 4.291 0 0 0 1 13.776l.013.332a4.292 4.292 0 0 0 2.628 3.63l.397.165-.165.399a4.29 4.29 0 0 0 5.603 5.601l.397-.164.165.397a4.291 4.291 0 0 0 7.924 0l.165-.397.397.164a4.292 4.292 0 0 0 5.602-5.601l-.164-.399.398-.165A4.29 4.29 0 0 0 27 13.777ZM14 2.203c1.186 0 2.21.723 2.643 1.763l.712 1.708 1.713-.704a2.862 2.862 0 0 1 3.737 3.74l-.704 1.71 1.709.713a2.864 2.864 0 0 1 1.762 2.644v.008l-.002.094v.008a2.864 2.864 0 0 1-1.761 2.534l-1.708.711.704 1.712a2.865 2.865 0 0 1-3.737 3.74l-1.713-.706-.712 1.71a2.863 2.863 0 0 1-5.286 0l-.712-1.71-1.713.706a2.866 2.866 0 0 1-3.738-3.74l.704-1.711-1.708-.712a2.863 2.863 0 0 1-1.762-2.644v-.008l.002-.094v-.009a2.863 2.863 0 0 1 1.76-2.533l1.708-.712-.704-1.712a2.865 2.865 0 0 1 3.738-3.74l1.713.705.712-1.708A2.863 2.863 0 0 1 14 2.203Zm0 18.287c-.274 0-.53.054-.761.15l-1.857.765.771 1.85a2 2 0 0 0 3.694 0l.77-1.85-1.856-.766a1.984 1.984 0 0 0-.76-.15Zm-8.008-1.315a1.999 1.999 0 0 0 2.612 2.609l1.853-.764-.77-1.853a1.983 1.983 0 0 0-.432-.643 1.99 1.99 0 0 0-.644-.433l-1.855-.771-.764 1.855ZM19.39 18.09c-.231.097-.45.24-.643.433a1.98 1.98 0 0 0-.433.643l-.771 1.853 1.854.764a2 2 0 0 0 2.611-2.61l-.763-1.854-1.855.771Zm-12.1-4.314c0-.274-.054-.529-.15-.76l-.766-1.858-1.85.772a2 2 0 0 0-1.23 1.768l-.002.086a2 2 0 0 0 1.231 1.838l1.85.77.767-1.856c.096-.232.15-.487.15-.76ZM8.603 5.77a2.001 2.001 0 0 0-2.612 2.61l.764 1.853 1.855-.77c.232-.097.45-.24.644-.433.193-.193.335-.411.432-.643l.77-1.854-1.853-.763Zm12.969.435a2.001 2.001 0 0 0-2.177-.435l-1.853.763.77 1.854c.096.231.24.45.433.643.193.194.411.336.643.432l1.855.771.764-1.853a2 2 0 0 0-.435-2.175ZM14 3.069a2 2 0 0 0-1.847 1.23l-.77 1.85 1.856.765c.231.096.487.15.761.15s.53-.054.761-.15l1.856-.766-.77-1.849A2 2 0 0 0 14 3.07ZM8.152 13.777c0 .389-.077.756-.215 1.09L7.23 16.58l1.712.713c.333.138.648.344.923.619.275.274.48.588.619.922l.711 1.712 1.715-.707a2.853 2.853 0 0 1 1.09-.214c.389 0 .755.077 1.09.214l1.714.707.712-1.712c.14-.333.344-.647.62-.922.274-.275.588-.48.921-.62l1.712-.712-.706-1.712a2.846 2.846 0 0 1-.215-1.091c0-.39.077-.757.214-1.09l.707-1.714-1.712-.712a2.842 2.842 0 0 1-.922-.62 2.845 2.845 0 0 1-.619-.921l-.712-1.713-1.715.707A2.84 2.84 0 0 1 14 7.93c-.389 0-.755-.077-1.09-.215l-1.715-.707-.711 1.713c-.14.333-.345.647-.62.922-.274.275-.588.48-.922.619l-1.712.712.707 1.713c.138.335.215.702.215 1.09Zm10.268 0c0 .58.115 1.131.322 1.634l.165.4-.398.165c-.503.209-.974.517-1.384.927a4.27 4.27 0 0 0-.927 1.384l-.166.398-.397-.164A4.27 4.27 0 0 0 14 18.198c-.58 0-1.131.115-1.635.323l-.398.164-.165-.398a4.267 4.267 0 0 0-.927-1.384c-.41-.41-.881-.718-1.384-.927l-.398-.166.165-.399a4.28 4.28 0 0 0 .322-1.634c0-.58-.115-1.13-.322-1.634l-.165-.4.398-.165c.503-.21.974-.518 1.384-.928.41-.409.718-.88.927-1.383l.165-.398.398.164A4.279 4.279 0 0 0 14 9.356c.58 0 1.132-.115 1.635-.323l.397-.164.166.398c.209.503.517.974.927 1.383.41.41.88.719 1.384.928l.398.166-.165.4a4.276 4.276 0 0 0-.322 1.633Zm2.292 0c0 .274.053.529.149.76l.765 1.857 1.852-.771a2 2 0 0 0 1.229-1.768l.002-.078-.006-.154a2 2 0 0 0-1.225-1.692l-1.852-.772-.765 1.858c-.095.231-.15.486-.15.76Z"

/** Официальный знак Kosareva Cloud из https://kosareva.cloud/logo.svg (сверено с https://kosareva.cloud/favicon.svg). */
private val KOSAREVA_LOGO_PATHS = listOf(
    "M207.003 191.39C207.005 213.955 207.009 221.554 207.018 221.771C207.024 221.929 207.033 222.178 207.039 222.325C207.344 230.123 209.374 237.444 213.037 243.957C214.808 247.106 216.961 250.053 219.44 252.722C220.189 253.528 221.152 254.488 221.951 255.228C223.479 256.64 225.134 257.978 226.843 259.184C231.487 262.46 236.723 264.92 242.267 266.431C245.885 267.419 249.562 267.987 253.299 268.138C254.47 268.185 255.917 268.187 257.069 268.143C264.344 267.864 271.306 265.977 277.578 262.582C283.078 259.606 287.949 255.506 291.963 250.472C293.041 249.119 294.063 247.694 295.01 246.222C295.129 246.035 304.21 231.511 315.189 213.944L335.151 182.006H356.753C376.473 182.006 378.355 182.007 378.349 182.022C378.346 182.03 364.4 205.276 347.359 233.678L316.375 285.317L371.652 340.594H284.588V361.3H421.642L342.448 282.106L378.676 221.726C398.603 188.516 414.912 161.334 414.92 161.322L414.933 161.3H323.672L300.77 197.944C288.174 218.099 277.807 234.686 277.731 234.805C276.487 236.78 274.958 238.679 273.394 240.189C271.045 242.459 268.502 244.156 265.588 245.4C262.996 246.507 260.149 247.188 257.245 247.397C256.564 247.447 256.274 247.458 255.47 247.464C254.737 247.47 254.333 247.462 253.77 247.431C247.315 247.09 241.083 244.553 236.368 240.348C235.981 240.004 235.718 239.754 235.288 239.326C234.855 238.892 234.684 238.714 234.368 238.363C232.823 236.65 231.526 234.757 230.512 232.727C228.926 229.554 228.008 226.057 227.771 222.29C227.757 222.073 227.75 221.958 227.724 221.393C227.715 221.218 227.711 216.201 227.709 201.581L227.706 182.006H284.588V161.3H207L207.003 191.39Z",
    "M207.003 284.322C207.005 301.588 207.009 307.421 207.018 307.648C207.024 307.815 207.033 308.076 207.039 308.227C207.296 315.036 208.801 321.715 211.48 327.932C212.362 329.978 213.375 331.982 214.495 333.903C217.725 339.433 221.875 344.347 226.794 348.463C232.729 353.429 239.626 357.084 247.044 359.196C251.771 360.541 256.615 361.241 261.591 361.297L262.176 361.303V340.597L261.738 340.59C260.343 340.569 259.118 340.484 257.799 340.319C254.443 339.897 251.122 338.963 248.049 337.578C247.225 337.205 246.337 336.763 245.583 336.347C241.785 334.252 238.421 331.471 235.647 328.133C232.337 324.151 229.973 319.488 228.726 314.491C228.183 312.311 227.85 310.028 227.745 307.771C227.739 307.644 227.729 307.432 227.724 307.3C227.715 307.121 227.711 301.311 227.709 284.179L227.706 261.3H207L207.003 284.322Z",
    "M184.234 161.267L130.445 361.102H92.304L146.093 161.267H184.234Z"
)

/**
 * Описание векторного знака бренда в исходной SVG-системе координат.
 * Хранится отдельно от [Path], чтобы тесты могли проверять геометрию без Android.
 */
data class ProviderLogoSpec(
    val viewportWidth: Float,
    val viewportHeight: Float,
    val paths: List<ProviderLogoPath>,
    val translateX: Float = 0f,
    val translateY: Float = 0f
)

data class ProviderLogoPath(
    val pathData: String,
    val color: Color,
    val stroke: Stroke? = null
)

fun providerLogoSpec(provider: ProviderProfile): ProviderLogoSpec = when (provider) {
    ProviderProfile.OPENROUTER -> ProviderLogoSpec(
        viewportWidth = 361.61688f,
        viewportHeight = 258.29777f,
        translateX = -19.81995f,
        translateY = -17.19926f,
        paths = listOf(ProviderLogoPath(OPENROUTER_GLYPH_PATH, OpenRouterLime))
    )

    ProviderProfile.SUBQ -> ProviderLogoSpec(
        viewportWidth = 600f,
        viewportHeight = 600f,
        paths = listOf(
            ProviderLogoPath("M84.81,85.57h143.13v143.13h-143.13Z", SubQYellow),
            ProviderLogoPath("M227.94,228.7h143.13v143.13h-143.13Z", SubQGray),
            ProviderLogoPath("M371.07,85.57h143.13v143.13h-143.13Z", SubQBlue),
            ProviderLogoPath("M371.07,371.84h143.13v143.13h-143.13Z", SubQGreenOfficial),
            ProviderLogoPath("M84.81,371.84h143.13v143.13h-143.13Z", SubQOrange)
        )
    )

    ProviderProfile.POLZA -> ProviderLogoSpec(
        viewportWidth = 120f,
        viewportHeight = 120f,
        paths = POLZA_LOGO_PATHS.map { ProviderLogoPath(it, PolzaLime) }
    )

    ProviderProfile.ROUTERAI -> ProviderLogoSpec(
        viewportWidth = 28f,
        viewportHeight = 28f,
        paths = listOf(ProviderLogoPath(ROUTERAI_GLYPH_PATH, RouterAiBlue))
    )

    ProviderProfile.KOSAREVA -> ProviderLogoSpec(
        viewportWidth = 342f,
        viewportHeight = 212f,
        translateX = -86f,
        translateY = -155f,
        paths = KOSAREVA_LOGO_PATHS.map { ProviderLogoPath(it, KosarevaTeal) }
    )

    ProviderProfile.CUSTOM -> ProviderLogoSpec(
        viewportWidth = 24f,
        viewportHeight = 24f,
        paths = listOf(
            ProviderLogoPath(
                pathData = "M4.5,6.5L10.5,12L4.5,17.5",
                color = CustomIce,
                stroke = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            ),
            ProviderLogoPath(
                pathData = "M12.5,17.5L19,17.5",
                color = CustomSteel,
                stroke = Stroke(width = 2.2f, cap = StrokeCap.Round)
            )
        )
    )
}

/** Готовый к отрисовке знак: Path-объекты созданы один раз и переиспользуются. */
private class LogoShape(
    val path: Path,
    val color: Color,
    val stroke: Stroke?
)

private class LogoArt(
    val viewportWidth: Float,
    val viewportHeight: Float,
    val shapes: List<LogoShape>
)

private val LogoArtCache = ConcurrentHashMap<ProviderProfile, LogoArt>()

private fun buildLogoArt(provider: ProviderProfile): LogoArt {
    val spec = providerLogoSpec(provider)
    val shapes = spec.paths.map { item ->
        val path = PathParser().parsePathString(item.pathData).toPath()
        if (spec.translateX != 0f || spec.translateY != 0f) {
            path.translate(Offset(spec.translateX, spec.translateY))
        }
        LogoShape(path = path, color = item.color, stroke = item.stroke)
    }
    return LogoArt(
        viewportWidth = spec.viewportWidth,
        viewportHeight = spec.viewportHeight,
        shapes = shapes
    )
}

/** Path-объекты знака парсятся один раз на провайдера и переиспользуются всеми экранами. */
private fun logoArtFor(provider: ProviderProfile): LogoArt =
    LogoArtCache.computeIfAbsent(provider) { buildLogoArt(it) }

private val BadgeShape = RoundedCornerShape(12.dp)

/** Рисует закэшированные Path-объекты знака, вписывая их в текущий DrawScope. */
private fun DrawScope.drawLogoArt(art: LogoArt) {
    val canvasWidth = size.width
    val canvasHeight = size.height
    val fit = minOf(
        canvasWidth / art.viewportWidth,
        canvasHeight / art.viewportHeight
    )
    val dx = (canvasWidth - art.viewportWidth * fit) / 2f
    val dy = (canvasHeight - art.viewportHeight * fit) / 2f
    withTransform({
        translate(dx, dy)
        scale(fit, fit, pivot = Offset.Zero)
    }) {
        val shapes = art.shapes
        for (i in shapes.indices) {
            val shape = shapes[i]
            drawPath(
                path = shape.path,
                color = shape.color,
                style = shape.stroke ?: Fill
            )
        }
    }
}

/**
 * Компактный брендовый знак без подложки — для вкладок переключателя
 * провайдеров в диалоге «Выбор модели».
 */
@Composable
fun ProviderBrandGlyph(
    provider: ProviderProfile,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp
) {
    if (provider == ProviderProfile.KOSAREVA) {
        Image(
            painter = painterResource(R.drawable.ic_provider_kosareva),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size)
        )
        return
    }
    // Path-объекты логотипа парсятся один раз на провайдера и живут в remember + кэше.
    val art = remember(provider) { logoArtFor(provider) }
    Canvas(modifier.size(size)) {
        drawLogoArt(art)
    }
}

/**
 * Бейдж-подложка 40×40 dp со скруглением и официальным векторным знаком бренда:
 * OpenRouter — разветвляющийся знак-маршрутизатор, SubQ — 5 квадратов,
 * Polza.ai — знак-вспышка, Custom — терминал «>_».
 */
@Composable
fun ProviderBrandIcon(
    provider: ProviderProfile,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val brand = remember(provider) { provider.brand() }
    val padding = remember(provider) {
        when (provider) {
            ProviderProfile.OPENROUTER -> 6.dp
            ProviderProfile.SUBQ -> 4.dp
            ProviderProfile.POLZA -> 5.dp
            ProviderProfile.ROUTERAI -> 4.dp
            ProviderProfile.KOSAREVA -> 4.dp
            ProviderProfile.CUSTOM -> 7.dp
        }
    }
    // Path-объекты логотипа парсятся один раз на провайдера и живут в remember + кэше.
    val art = remember(provider) { logoArtFor(provider) }

    Surface(
        color = brand.badgeColor,
        shape = BadgeShape,
        border = BorderStroke(1.dp, brand.accent.copy(alpha = 0.55f)),
        modifier = modifier.size(size)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            if (provider == ProviderProfile.KOSAREVA) {
                Image(
                    painter = painterResource(R.drawable.ic_provider_kosareva),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Canvas(Modifier.fillMaxSize()) {
                    drawLogoArt(art)
                }
            }
        }
    }
}
