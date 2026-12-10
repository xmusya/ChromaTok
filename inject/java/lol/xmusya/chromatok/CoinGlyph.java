package lol.xmusya.chromatok;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.Base64;

final class CoinGlyph extends Drawable {
    private static final String NOTE = "M73.25,26.62 L72.62,26.72 L72.51,26.76 L72.19,26.81 L71.98,26.88 L71.35,27.02 L71.14,27.09 L70.93,27.12 L70.72,27.19 L70.51,27.23 L70.29,27.30 L70.08," +
            "27.33 L69.87,27.40 L69.66,27.44 L69.45,27.51 L69.24,27.55 L69.03,27.61 L68.82,27.65 L68.61,27.72 L68.40,27.76 L68.19,27.83 L67.97,27.86 L67.34,28.04 L" +
            "67.13,28.07 L66.92,28.14 L66.71,28.18 L66.50,28.25 L66.29,28.28 L66.08,28.35 L65.87,28.39 L65.65,28.46 L65.44,28.49 L65.23,28.56 L65.02,28.60 L64.81,2" +
            "8.67 L64.60,28.71 L64.39,28.77 L64.18,28.81 L63.97,28.88 L63.76,28.92 L63.54,28.99 L62.91,29.13 L62.70,29.20 L62.49,29.23 L62.28,29.30 L62.07,29.34 L6" +
            "1.86,29.41 L61.65,29.44 L61.44,29.51 L61.22,29.55 L61.01,29.62 L60.80,29.66 L60.59,29.72 L60.38,29.76 L59.75,29.93 L59.54,29.97 L59.33,30.04 L59.12,30" +
            ".07 L58.90,30.14 L58.69,30.18 L58.48,30.24 L58.27,30.28 L58.06,30.35 L57.85,30.39 L57.64,30.46 L57.43,30.49 L57.22,30.56 L57.01,30.60 L56.79,30.67 L56" +
            ".58,30.71 L56.37,30.77 L56.16,30.81 L55.95,30.88 L55.74,30.92 L55.53,30.98 L55.32,31.02 L55.11,31.09 L54.90,31.13 L54.69,31.19 L54.47,31.23 L54.26,31." +
            "30 L54.05,31.34 L53.84,31.40 L53.63,31.44 L53.42,31.51 L53.21,31.55 L53.00,31.62 L52.79,31.65 L52.58,31.72 L52.37,31.76 L52.15,31.83 L51.94,31.87 L51." +
            "73,31.93 L51.52,31.97 L51.31,32.04 L51.10,32.08 L50.89,32.14 L50.68,32.18 L50.47,32.25 L50.26,32.29 L50.04,32.35 L49.83,32.39 L49.62,32.46 L49.41,32.5" +
            "0 L49.20,32.56 L48.99,32.60 L48.78,32.67 L48.57,32.71 L48.36,32.78 L48.15,32.81 L47.94,32.88 L46.46,33.24 L45.83,33.42 L45.62,33.46 L44.67,33.76 L44.3" +
            "5,33.89 L43.93,34.09 L43.61,34.29 L43.29,34.52 L42.87,34.96 L42.72,35.17 L42.53,35.49 L42.49,35.60 L42.43,35.70 L42.32,36.02 L42.20,36.44 L42.08,37.39" +
            " L42.08,37.81 L42.06,38.02 L42.07,64.28 L42.03,64.49 L42.03,64.92 L41.98,65.23 L41.95,65.65 L41.90,65.76 L41.85,66.08 L41.79,66.18 L41.75,66.39 L41.68" +
            ",66.50 L41.65,66.60 L41.53,66.81 L41.40,66.99 L41.19,67.25 L40.94,67.45 L40.55,67.68 L40.24,67.80 L40.03,67.84 L39.92,67.88 L39.50,67.94 L39.29,67.94 " +
            "L39.08,67.97 L38.55,67.98 L38.44,68.00 L38.34,67.99 L38.23,68.01 L38.02,68.00 L37.18,68.01 L36.44,68.05 L36.12,68.11 L35.70,68.15 L35.49,68.21 L35.17," +
            "68.26 L34.96,68.32 L34.65,68.38 L34.33,68.47 L34.22,68.52 L34.01,68.57 L33.38,68.80 L32.85,69.03 L32.12,69.41 L31.59,69.73 L31.27,69.95 L30.74,70.37 L" +
            "30.37,70.72 L29.88,71.24 L29.56,71.67 L29.23,72.19 L29.20,72.30 L29.12,72.40 L29.09,72.51 L29.02,72.62 L28.81,73.14 L28.72,73.46 L28.61,73.99 L28.58,7" +
            "4.20 L28.56,74.94 L28.59,75.36 L28.72,75.99 L28.81,76.31 L29.02,76.83 L29.09,76.94 L29.12,77.04 L29.20,77.15 L29.23,77.26 L29.56,77.78 L29.97,78.31 L3" +
            "0.37,78.73 L30.85,79.17 L31.27,79.50 L31.90,79.92 L32.85,80.42 L33.70,80.77 L34.01,80.88 L34.22,80.93 L34.33,80.98 L34.75,81.09 L34.96,81.13 L35.17,81" +
            ".19 L35.49,81.24 L35.70,81.30 L36.12,81.33 L36.44,81.40 L37.07,81.44 L38.44,81.44 L39.08,81.40 L39.39,81.34 L39.81,81.30 L40.87,81.07 L41.50,80.89 L42" +
            ".13,80.66 L42.24,80.60 L42.66,80.44 L43.08,80.23 L43.61,79.94 L43.93,79.73 L44.24,79.52 L44.67,79.19 L45.18,78.73 L45.51,78.37 L45.74,78.10 L46.05,77." +
            "68 L46.37,77.15 L46.41,77.04 L46.48,76.94 L46.78,76.20 L46.92,75.78 L47.01,75.36 L47.13,74.72 L47.16,74.09 L47.19,73.99 L47.20,73.78 L47.23,73.67 L47." +
            "23,72.83 L47.25,72.62 L47.25,47.09 L47.27,46.88 L47.27,46.46 L47.34,46.04 L47.37,45.62 L47.47,45.19 L47.57,44.88 L47.71,44.56 L47.89,44.24 L48.13,43.9" +
            "3 L48.36,43.69 L48.57,43.51 L48.78,43.35 L49.10,43.16 L49.73,42.85 L50.36,42.63 L50.57,42.59 L50.68,42.54 L50.99,42.47 L51.10,42.42 L51.31,42.38 L51.5" +
            "2,42.31 L52.15,42.17 L52.37,42.10 L52.58,42.06 L52.79,41.99 L53.00,41.96 L53.21,41.89 L53.42,41.85 L53.63,41.78 L53.84,41.75 L54.05,41.68 L54.26,41.64" +
            " L54.47,41.57 L54.69,41.54 L54.90,41.47 L55.11,41.43 L55.32,41.36 L55.53,41.33 L55.74,41.26 L55.95,41.22 L56.16,41.15 L56.37,41.11 L56.58,41.05 L56.79" +
            ",41.01 L57.01,40.94 L57.22,40.90 L57.43,40.83 L57.64,40.80 L57.85,40.73 L58.06,40.69 L58.27,40.62 L58.48,40.59 L58.69,40.52 L58.90,40.48 L59.12,40.41 " +
            "L59.33,40.38 L59.54,40.31 L59.75,40.28 L59.96,40.21 L60.17,40.17 L60.38,40.10 L60.59,40.06 L60.80,40.00 L61.01,39.96 L61.22,39.89 L61.44,39.85 L61.65," +
            "39.79 L63.12,39.43 L63.33,39.36 L63.54,39.33 L63.76,39.26 L63.97,39.22 L64.18,39.15 L64.39,39.12 L64.60,39.05 L64.81,39.01 L66.71,38.52 L66.92,38.48 L" +
            "67.13,38.42 L67.45,38.37 L67.66,38.31 L68.29,38.23 L68.40,38.20 L69.13,38.20 L69.66,38.32 L69.87,38.40 L70.08,38.51 L70.40,38.75 L70.52,38.87 L70.76,3" +
            "9.18 L70.98,39.60 L71.08,39.92 L71.19,40.34 L71.22,40.76 L71.28,41.08 L71.28,41.50 L71.30,41.71 L71.30,57.32 L71.28,57.53 L71.27,58.06 L71.21,58.38 L7" +
            "1.19,58.69 L71.06,59.22 L71.01,59.33 L70.96,59.54 L70.89,59.64 L70.85,59.75 L70.64,60.06 L70.51,60.22 L70.19,60.51 L69.87,60.70 L69.56,60.84 L69.13,60" +
            ".95 L68.71,61.01 L68.50,61.02 L68.40,61.05 L66.39,61.07 L65.97,61.09 L65.65,61.15 L65.13,61.19 L64.07,61.41 L63.65,61.52 L63.54,61.57 L63.33,61.62 L63" +
            ".23,61.67 L63.02,61.72 L62.28,62.02 L61.54,62.38 L61.01,62.69 L60.70,62.90 L60.28,63.21 L59.96,63.48 L59.54,63.88 L59.27,64.18 L58.77,64.81 L58.45,65." +
            "34 L58.41,65.44 L58.34,65.55 L58.31,65.65 L58.25,65.76 L58.13,66.08 L58.02,66.39 L57.91,66.81 L57.88,67.13 L57.85,67.24 L57.81,67.55 L57.81,67.97 L57." +
            "93,68.82 L58.04,69.24 L58.23,69.77 L58.54,70.40 L58.88,70.93 L59.31,71.46 L59.64,71.81 L59.96,72.11 L60.49,72.53 L60.80,72.75 L61.33,73.08 L62.17,73.5" +
            "1 L62.49,73.64 L62.60,73.70 L63.44,74.00 L63.76,74.07 L63.86,74.12 L64.81,74.33 L65.23,74.38 L65.44,74.43 L65.97,74.48 L66.29,74.49 L66.39,74.51 L67.6" +
            "6,74.51 L67.76,74.49 L68.29,74.46 L69.24,74.33 L69.45,74.27 L69.77,74.23 L70.61,74.00 L71.14,73.82 L71.67,73.61 L72.51,73.20 L72.93,72.96 L73.56,72.53" +
            " L74.09,72.11 L74.51,71.71 L74.83,71.35 L75.17,70.93 L75.51,70.40 L75.83,69.77 L76.00,69.35 L76.13,68.92 L76.24,68.50 L76.28,68.19 L76.33,68.08 L76.38" +
            ",67.55 L76.42,67.34 L76.41,67.24 L76.45,67.03 L76.47,66.71 L76.46,65.97 L76.48,65.76 L76.48,30.74 L76.47,30.53 L76.47,29.79 L76.44,29.48 L76.41,29.37 " +
            "L76.42,29.27 L76.34,28.74 L76.24,28.32 L76.13,28.00 L76.07,27.90 L76.03,27.79 L75.91,27.58 L75.67,27.28 L75.55,27.16 L75.25,26.92 L75.04,26.80 L74.83," +
            "26.72 L74.30,26.60 L74.09,26.58 L73.35,26.60 Z";
    private static final String TILCAYO = "iVBORw0KGgoAAAANSUhEUgAAAIAAAACACAMAAAD04JH5AAAAkFBMVEWNsqPc8ehZiXZ5o5KkxbcuZlC21MdGemX5/ftvdnQYVT2nsa1fnWppo5sma2Dh9exvmoms6LLX7eMA//8yaVN0n42v7usWYj" +
            "NHe2aIr59ZiHUA/wC31ciStqekxrelxrhcjHh///9EeWR//3+z0sQDNR40bFUAAP8OTDN/fz9mzJmqqlX/AAD/qqoAAABsmYb1pDJ4AAAAMHRSTlP+/f7+/v7+/gYG/goOFBBfXxGgAViUDApol2gB" +
            "oV1tl5wCmwJnC6UBRgQFAwEDAP6pmt2vAAATRElEQVR42r1biXbbuLIEARCUrCV2Fq9xnGUyb7n3Ef//d6+rqgHKa5yxcnVmcmxZIoq9VFc3wDC/5bWaVwNe7+yHf3iJ8Nb1S7BXGd7Nm5v/OIDVaj" +
            "XkEJIhyOX979jgw+ooAM7m94MtnlI1DGaDVyNYz8tnw5sdkPAyG7wegX3xKBYAAPNAhglqTGVYrT687v53pdw1DOEtHnjnAGz9GGt5tzp/VeRsQzG08/nbLUAA9sL6MYb387dXOGEzf8p56A57A4Dz" +
            "+V2x+88lA8AUEYfrXyLYzqc5l2F4fxQASIKcs5lgMgDZrnq2+lUAbMkb9tH55gguCI7AAIyRl928TAC7C9KGsaeT5xEAGIKQ4jiaD4bhr5dzcTd/MuLC+kcAsJ7PSj4wQYVrh93q2/Nf+UEHhMD6cQ" +
            "QLbIdCEkIqxorkWoLrGcxfa0UEHAnAHgDsinilduFvq9XzDriM1T1wBAD2Mio2AECQjA/bnZ098+mb9RxT8PWPAWA1f7ZaYAAqylF2Cwyb50wABxiCMhwCfQuA/52/FNFgRT0MboLPz0SBUVCy9fPx" +
            "AFhVyQAwOYCgKw+7+duTGmAfW6QeJw3tAruSUwILEkG79NMm2M6XNYYeAsNxJNnnoYY6jRPckNqlzQTrJ8xlBkAM+meOUAtQ2L4MlgbTaAjqcm9Gh2dPG6AuZjoKALsvK4Wg4RG1qIWXmfeRDz6s91" +
            "PtHDAcpRzTBLeDReFIBMms6yF2vto9NoA56V4Mbo4AwHg/l0gAsEEZSm723W122+16vdmsFAFrhElYXLA9jgvO5tMhRDcB7OvXPz1EuV5bwibji7CkyuejNCbIg4thMDkEBCzHfv2crj6dnl5//XT3" +
            "ZUsPWLWKJEz/wNX8D0XpemWqa7XdbHbf1j/Of3ybt6XIBBOrUY/DARSBsAifTrcfv1fQ5UEQvvtNAOvzzXpztv7xOL9n9GZRFrCrt0wohgtlKhsQk2ygS0DoQbj6PQDLupvt9q7cXd9+Od3sdl82Py" +
            "0RwxTS1KIw524AeNzYyQCif4FuPeCK7esBnFsLOG/ubk9vb7e7T6HA0LaMAs7uDh6gCSZbrJSe6GYL1GorPrQMGPsAwKstoI+tG4E2C+aFUZAFsQIACl0Jy/pQC6mxAxDE+tsAjCz+ev/+c16WawG2" +
            "pHSOjiBaNeiqwL1hJin8zQz1DwCcz7vPB+vmMLiRi6UU/Yv7jKO5N8IEFnmtJBXDJQPxM8bTHpS/AcBuf/fg1nFlRLZd0NbHDds7ifaPJ+NIbVZ83dGqBAIAGgSpYH/LzYVlM3/4BYD1ziB+Pkxsty" +
            "wir7iRlfgFIZgMRpxSB2Amz/UkIkgReyXDAUvc7H8FAAY6c8PnzHsoxQGUFhK58odia59MYRohjSuEWQ684zpWy0YSUjGUdVoQrOb/ewmA5f3u9r3uJJG+MrRnKDB5VnTxRiotYll4YqtbIiI0C1I/" +
            "GC9JgQUgMLME6KYyvIoJV/P6rtkqSeloEpRV9Kn/Ss/LzIJsC3qUYWIRLSpYfwxuVv6DL3oe714CYB3slV+cBIYyG4RDPFMqxFVub2SospMYUA8RhchL+9UKtXkGJTrw1s1HtTiAvG7sGp5af9N8DD" +
            "9y+e48uwDhYB6QaiddyEJTRhXmtr/VHKuZyxxjEWGoiB6hkvxS9ePzAKzadTZDuyEgpfQMsmxCSscmxG0lW18Fx1bXvATtooXGVEmIBge4LVuzUiifPgvA1r/qoZJJpGZrAS+cSsLKFZWt0xMWr6j4" +
            "CXRnIWc/8nNmApBGcDUqV/CaX1vvEB7H/1XpmZZ5t5nkI2PbSgnawvzZSDewN6TesjQMahECvAGCQvRVuxGFcnXRUuLPp4NwNZ/dwVtUN7DdyNkLxRbDKUnaWebV7hKrAQTgU1M17BHMZAYAXYKe6I" +
            "Q8jtW/dT3vngCw2uwTq4ucy1u1IpocDmISVT/XsJRDcLyWzTRD4n8ampzEIZkNLAhRFc0I08nk3wvb1foxgO18ZYQHhxWV2RC6q80riRLDLFGbADbSyan2OQ0AVMafvS0AwSJfdcj4wX6Lqdxr4MLD" +
            "ERpoxgoN6cW4C8bweCh0LHhdpUB1FhkR2rwykYsRKWbwCoI2yWo3HqjGgsE5GWMzwU+Wg0MA65szUCbuQgYwHYfUVuIUMHwJKgsKU5JQG5FUuKrWDAa2MYDlugEI0MwUTUBp9RlG8eQ5nbcPAVgCgG" +
            "OiqA+LR6+gRVRMMAaikBky89Nb88QxBbFUbSEgCaCKJxQm4yYLTIPTAQyf6IP7LggIwCkpuSzOe7uHW5i8tUQwpilC8uDStmzy0MfgHm+WwluQBQYGJbO0OgAl8NeHWXC2OmOm0sBF+lHuzpYLFlJe" +
            "+uwPuXoWFi2tORGNseiHLAByDj+RAaB2TfAIAPVHcVGfhUK1Z4LuJZ+Da7Ks70yVGHrygoe4aKxYharcUmHyqC1KJ4smOIXmCgcC7Kz3FAXa0v/F+kiHynpid5IP1Blvja159kA0kmCvap+vTMPEIF" +
            "Ffli0yl94hQxaFgzG+y9cidkVDAwuKUSE2MqLZSUpEVblTEN0AjAVb9cTUIf6JsAALQeIkLdpvBsz4cRSzwwQLgPlOPkdu2Xeqxl6FpXbCHQUWwV4ClIHWl4qESQQJygA9Emxg64yeqJAm9n8Z6gnf" +
            "PiGCfD3vO4D1aitRz/UpcAIbO1Aqut+J8USjwDUFDIgBlVFbpEYP6DzYJ6ekiQF0GsUUqqcByKABXMlqJq19eQDA9jGCFxitn3LbDcE1T6D5IYuC5yEZEMprTEFtSXsZ2yMD/WfV9Fa+64m38aou10" +
            "ZFoTngCxzMioUlK5fPyL8RHpjoZIy5ioSSGMCYcgLx8W4nasII84YOJztvRGoShae9h8SBBRYAm1wSCh0YsFJOMAK5EUEeLZkdKKSgsi5RfI1YFctTAg8k4JoXiyRXLFTEjsuWhm5KebEAN1Iq5Ttl" +
            "KL2KjMLNs8RmrDuZI3jfLLlwAYv1ZBHP8Q8ABEaZv8x8RWFoAIyFHJTVqSxN0ABYGeRNIbT4xQRG9J0YxnhhZ5AIY4xugUQVhihVxDC5ItOwv4LYKiGlJr2FgUppoiRojHsRfO8D+tKMKG6nquT7xY" +
            "Uw7oV9vrQZuA+G4AgCpQq1Ko2HRgiDM1R2C0zmNwYneMABbOZTCAgAQNbrDnFFWZtqp5sesjOw5roNGJmZfEeeADuAiGQIXcuai8zi4OkpLvli7bdccIGSjU0fWJ0dVpXIDNJbjHkKpISwS7I/TTAp" +
            "rE1GmrXgMtKw7sC9SXshjN0oMTmZNgCbecubRbXHAuysRpd3rGJFpkfgkfmCQ9Ang8o3xlBmHk6jRLVkRd9LwFWqJClvNhDAGQH8WN9xgCJjMQVboLHZSPI5OI/Mn7OMrSCIi2SNPje39xBDQMM5tr" +
            "ga13ap4Tr3VjFwNt+ijRql7AL7ipH9BcfAEToU7V/UrK8m36/GR5KrHy8OVSvikxPBNIZwl3BWGvoY41bFaDt/RQiEthUevPOLKbSQVz9gbuFZAdRJblMk6lD3KKo4GolYBQO28Ijg+YKCQUYK3jPx" +
            "O9hcCtzNhACByMjeW2DUEaluW6lleCHpef9YedKlfauEVRdKRQ48IUNycER/qJe2fgJM3ybG3DVqADjikxPU5iS1O0nuY5UVmNzUzyReqEz/xDoXmUi0AN0FTzgMCmW0usgI+ezsw9oBXHF9Fg1qG6" +
            "h7Bl7yqEgsSjQeO2aSApmAQSjb+7hWnoCxpFaUmUjuovEilW7Gvsr5vFgALQ5XlK6xwpiT9LYknReFEA6OTODD5CH6Lo5STeiZEpTBxCKWWBEYExpmBJX8MqzX/z4AkGW7KBIGb/BkSFXYIgSm6l1f" +
            "pjCrEuLVa2Up3qEITIwSZVbQYudlCIFGG+JhAdjQBQPnHNxaJU8wbaMboXbhx/VpUG9IKk1QKJT196KBAt0WDdhSGezeY1d0Z703XPNQB1N9Uv9AHEFCTEPvSl97SEj2gV+oNskMmqAwFcugn7IzRH" +
            "L+95b/0a6ZjcIx85YHuErV+vhS4+NUO5sYvtHpRuniad7XZ6VNUaOFweeYrk3QyfkO8381AFYKs1hAkV1ZFkL1suH1SDMAZmXt9FK7ERJN37oaOoR0ltTY0ADqq/rO8aZNSPbzpZrurJBOSQMf34rj" +
            "r0oIUngOrfGoUgO+ed4HFmoONWAN+hkI1DO1nuRzP2vSAKB9h8iGPZM8ME30AMqf7I+/5KytWhWdCk1GovMwIJvJHSqBnhY2LVNL793upp84AoCPiR2f5i9J/IN6BO4njU3eALM0Yy7KEKQoBjul1p" +
            "hmv/s2jcy8Y1s2SjMMjwa1ALCdr5F5Sqnqy2g7FAtH+ZvkY79CGshRaotGDAyzeiavOQ9ezlGHLeXneXsPwGVi6VO0e7Ar0qoaM4pkCILabxYfVCvk+k19IlumcjjjL85WB9CCn2FaXFDRFGnAzhkc" +
            "HT1NjME4ed3FD5PD9MxgDHiGUh7KHSUsW8Qc7DISFky38+7wROUOQVhJ6D7y1OEs0W31lE8qcT6M5D8pOYSY2jmaUHshu7fVcW/PKe/uH+n8MO+qMlxVrhVgyR9qCrrcA86HEZrJmTOIs3qhhoSwT2" +
            "JKlu974uB1de94Q0Bf+D2oDwl95EX9BmtUxoBHJXkvpqbY6Qp+Lmo8ywYeVohetvJTAP66d97MJVlrS0I7khNU6qU7Km+Y2VCbRlDMJUkCGMsPVwYFaNUHeyws0/bHAP5nvvbOKut4ZjcG/oOmYWvH" +
            "XPITrGwkiY+TcVmgzcqCksTdQqU3lAVMOX3oAhwv8fYnt2tIiJCEo8RHVcfiVZjCtwoj1Umb0yXnJW9o/FJUO80WjwDs5/1Ep4bcvtCMYWtEX4M8oEkItwYmRqg3iNqaT/o39JxgT83fUJyaeO9bho" +
            "sFPsbkXBoOX9Kmyd2tDRGvSZEycxqdKqJ6Qi/noe8fdBvkJQRO7VDfwyC8tMY/p97ALMrPiY9SjXKFce+dC3QXpBPaKPzFa0TnRV7DL9k3+h4d8Qk8YvN39BY6t8bF27/aSFadiMq/RgJsQKq6w1E7" +
            "Nl06t0DIvtW3nF0ZcKDkEYB59aULvuXbHkhNgjMOlPhsGJAHVbs3tEBl56/mgbeu1YPrggZg/+CMEdvzm4t+RLjpcK3cO2CvvpH7RVInKTgHMAKwaTeRtKLfB/atG70YMYYuBW+eOF2/2s7aD20AxC" +
            "c+AlBPXBXsygS6h5FrXVwSYagPi14ZNM6XLWwmNYQH2/YPjvFsVu+HwxSgyEk9uVSamJFYge8qILC+YCoGY+8lOHCH0qw4OpCfO+bWAMx/YXrYWUgyy2OAtVgWSPqJ1KxFq9gYdbP17/paya1LWYbr" +
            "T5x4DQfPaijyGwvKxhpAi2kYApw3JO/8RnGTtiy5U8Nq5IHYOs0lBews0LNPWKy0VS+q9xGQ5xxLgXKxesarDro4blShW7fVmzLxkrgceNmvnn3EA8ek2TZEDzHtgbE4sgXVEknjWNEGOyRi9GRIMg" +
            "0EXs9nNJ3tWMn5/DwAnJO+8lVqs4APgvz4Pt3gOJLL1TF6pZI+TeGgnrRs7Cx89dSB33B4aGOvO9Vda/nqhqgNQMPBs6TcSqJqiAKzkHlqNNTWL2G3Wb34lI0FyFryJnrfpRuWMQ4B6O+aPoB5kuYQ" +
            "yAkNutjptK7EIZTdkyfvH+ycbr/Knf32HYsAxP6ed2SxSVcHOEV1NcHLcPZmHevfzbtfP2e0nn9+VTw1+o8dCAFQIETfKEo6Utw3pfQzK3bTeNpE1Dbl7jUPOhlPXX7ngC02WnEW9lfyyQ9mGA0fwz" +
            "R5uHAiltKBtpEDNqv165602tt/H0dBiAdlIPZMOPglqkb6iLr36wfDNG/WbDK/ee2jXuuL2SQSAPgcwtfqCKhEGjCGzEQGJHvHdCgrQztD+fyjH+HpY+jXSVPOE2V6rA8AHFqDDNDUYI1LPVNhZBLe" +
            "PvsI0nMnqU6ng12Pw1WjTmd6RIiBFDJi8dgLWNX8TPOI9W8+bWcd6/fvtvTfH/c/L/bfp2VNjw6NAatzsP/dJWtoWaMecShXLzz2EV44Rbq+6Lj3l9/HTjyTZuGerJ4uPphkS9R2DaRGS3iogl71vK" +
            "G0436Pfy7443dSr/6LmobjIGNrYr1BYhs/Ti6hefLserV58wOPeyC52O8//s0ZnUxBDG0szg12H9uMGiJhv95McPfio0evP9h8I3/8/MjBL1/3wsLZefINQ/nAhoRx9ePmWI983uzpGJhBt6m0nMaW" +
            "ICk0BKOC0Bzw3zyrcsRnTmmIi4v9Bf3B3ZnYBQO4yMFNfoZzN3849kOv635LFx+9S+4kEepCIDxK934+/zNP3d7cMDnWke1R50bfuPDz/nwkefXnnjtma+9M4JGYkk/nucWVYYF//UkAoExNk7RPhx" +
            "bRAdhGBY/wnb/8AOBbAWC6oDGmdhG6Dyp2Isvwy2cg3wwAOz5SKZPKQ1IahMKjPHy2888CwBNfn1L8+/J0t70+3a3n1WUDgD2jB2PBPwEAC9znmj1ckLnhkvrzPH8QwLwzvbnd20M9u/32gwDZ4z1X" +
            "FCNf7o+EHr3+H1htZ8CgQpdOAAAAAElFTkSuQmCC";
    private static Path note;
    private static Bitmap tilcayo;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF oval = new RectF();
    private final boolean outline;
    private boolean back;
    private float squash = 1f;
    private int alpha = 255;

    CoinGlyph() {
        this(true);
    }

    CoinGlyph(boolean outline) {
        this.outline = outline;
    }

    void back(boolean value) {
        back = value;
        invalidateSelf();
    }

    void squash(float value) {
        squash = Math.max(0.02f, Math.min(1f, value));
        invalidateSelf();
    }

    private static Path note() {
        if (note != null) return note;
        Path made = new Path();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[MLZ]|-?[0-9]+(?:\\.[0-9]+)?").matcher(NOTE);
        java.util.List<String> tokens = new java.util.ArrayList<>();
        while (m.find()) tokens.add(m.group());
        for (int i = 0; i < tokens.size(); ) {
            String command = tokens.get(i++);
            if (command.equals("Z")) {
                made.close();
                continue;
            }
            float x = Float.parseFloat(tokens.get(i++)), y = Float.parseFloat(tokens.get(i++));
            if (command.equals("M")) made.moveTo(x, y);
            else made.lineTo(x, y);
        }
        note = made;
        return made;
    }

    private static Bitmap tilcayo() {
        if (tilcayo != null) return tilcayo;
        try {
            byte[] raw = Base64.decode(TILCAYO, Base64.DEFAULT);
            tilcayo = BitmapFactory.decodeByteArray(raw, 0, raw.length);
        } catch (Throwable ignored) {
        }
        return tilcayo;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        float side = Math.min(b.width(), b.height());
        if (side <= 0) return;
        int save = canvas.save();
        canvas.translate(b.exactCenterX() - side / 2f, b.exactCenterY() - side / 2f);
        canvas.scale(side / 108f, side / 108f);
        canvas.scale(squash, 1f, 54f, 54f);
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        if (outline) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3f);
            paint.setColor(0x8C0E2A1E);
            paint.setAlpha(alpha * 0x8C / 255);
            oval.set(1f, 8f, 107f, 106f);
            canvas.drawOval(oval, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        paint.setColor(0xFF3E7E62);
        paint.setAlpha(alpha);
        oval.set(4f, 18f, 104f, 106f);
        canvas.drawOval(oval, paint);
        paint.setShader(new LinearGradient(0, 8f, 0, 96f, 0xFFA6E4C7, 0xFF6DBA97, Shader.TileMode.CLAMP));
        paint.setAlpha(alpha);
        oval.set(4f, 8f, 104f, 96f);
        canvas.drawOval(oval, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        paint.setColor(0x80FFFFFF);
        paint.setAlpha(alpha * 0x80 / 255);
        oval.set(14f, 17f, 94f, 87f);
        canvas.drawOval(oval, paint);
        paint.setStyle(Paint.Style.FILL);
        if (back) {
            Bitmap face = tilcayo();
            if (face != null) {
                canvas.save();
                Path clip = new Path();
                clip.addOval(new RectF(17f, 20f, 91f, 84f), Path.Direction.CW);
                canvas.clipPath(clip);
                paint.setAlpha(alpha);
                canvas.drawBitmap(face, null, new RectF(31f, 25f, 77f, 71f), paint);
                canvas.restore();
            }
        } else {
            canvas.save();
            canvas.translate(54f, 52f);
            canvas.scale(0.55f, 0.5f);
            canvas.translate(-54f, -54f);
            paint.setColor(0xFFFFFFFF);
            paint.setAlpha(alpha);
            canvas.drawPath(note(), paint);
            canvas.restore();
        }
        canvas.restoreToCount(save);
    }

    @Override
    public void setAlpha(int value) {
        alpha = value;
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
        paint.setColorFilter(filter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
