# My Calculator Pro

Basic calculator with big real-calculator keys (brackets, %, ANS,
memory MC/MR/M+/M−, exact BigDecimal arithmetic) plus 63 everyday
tools in 14 categories:

- 💰 টাকা ও বাজার (12) — Loan/EMI, interest, discount, profit/loss,
  detailed Zakat, tax/VAT, tip & split, electricity, fuel, salary,
  unit-price compare
- 🏠 জমি ও নির্মাণ (2) — land, wall construction estimate
- 🎓 পড়াশোনা (5) — percentage, average, ratio, GPA/CGPA, marks & grade
- ❤️ শরীর (8) — BMI, BMR, age, water, birthday, sleep, dog/cat age, steps
- ⚖️ ওজন (4) — weight converter, planet weight, cooking measures, gold
- 📏 দৈর্ঘ্য (3) — length, area, volume converters
- 🌡️ তাপমাত্রা ও শক্তি (3) — temperature, energy/power, pressure
- 👕 Size (4) — shoe, clothing, ring, screen size
- 🧮 গণিত (7) — GCD/LCM, prime, fraction, power & root, factorial,
  number to words, Roman numerals
- ⏱️ সময় (6) — date, time, stopwatch & timer, time/speed converters,
  speed & travel time
- 📝 হিসাবের খাতা (3) — calculation tape, voice হিসাব, bazar list
- 🔬 বিজ্ঞান (3) — thunder distance, earthquake energy, planet age
- 📱 ডিজিটাল (2) — any-to-any currency+crypto converter, data converter
- 📈 Live দাম (1) — gold/silver/remittance live; fuel, electricity,
  LPG, DSE, essentials, cement/rod honest manual last-known prices

Menu categories are collapsed by default — tap a category to expand
its tools, tap again to collapse; menu search auto-expands matching
tools. Formula page (Menu → 📐 Formula list): all 63 tool formulas grouped by
the 14 categories, serial numbers, examples, search, tap to open
the tool. Result cards show result and breakdown only, no formula.

Search (Bangla + English, searches all categories), Favourite,
Recent, History, White/Dark/System themes. Back returns to the
previous page; exits only from Home.

Internet is used for GitHub update checks and live currency/crypto
rates (ExchangeRate-API daily fiat rates, CoinGecko public crypto
prices (top 250 by market cap)), cached offline with their date; manual rate override is
available. Prices are information only, not financial advice. Electricity
and construction results are estimates. Voice calculation uses the
phone's own speech recognition.

Design 1 Physical Luxury (chosen from mockups): plain header, deep
emerald casing with gold trim, MASHRAFE brand plate, realistic
segmented photovoltaic solar strip (dark blue-brown cells, silver
busbar grid, glass shine), fully visible BASIC/ANS display labels,
pale LCD with expression left and live result huge right, utility
row (brackets, memory, Tape, Copy, history), emerald raised keys,
red C, orange backspace, gold equals, dark pill bottom navigation.
White mode lightens the page around the emerald device; Dark and
System match the mockup. No history strip or voice button on Home.
Header (every page): menu, logo, one-line auto-sized app name and
subtitle, and search always fit one row — no wrap or clipping on
small screens or with large system fonts, White or Dark.

Developer: Md. Mashrafe Fardoush

## Tests
`tests/CalcEngineTest.java` — 556 JVM self-tests for arithmetic,
finance, health, converters, math and the everyday tools.

Every input box shows a small generic example placeholder
(e.g. Obtained marks → "Example: 85") in Bangla/English by language;
the label stays above the box and the example disappears on typing.

Calculations are not remembered: exiting and reopening the app
starts the Basic Calculator and every tool fresh, with example
placeholders only.
While the app stays open, moving between pages keeps the current
calculation. History, tape, favourites, settings and manual
prices/rates are kept; a running stopwatch/timer also continues.
Each tool has a Reset button. Page/tab/popup/result
transitions are smooth fade/slide with no flicker, and respect the
system reduced-motion setting.

Age Calculator shows exact live age to the second (years, months,
days, hours, minutes, seconds) with total days/hours/minutes/seconds
and a next-birthday countdown to the second, ticking every second
while the page is open. Birth time is optional (example placeholder
"10:30:45 am"); without it, start of day is assumed and the result
says so clearly. Leap years and month-end birthdays use exact
calendar anniversary arithmetic.

Gold result also shows an estimated-price table in BDT for the entered
amount in all karats (24K/22K/21K/18K: total, per vori and per gram,
selected karat highlighted) from the live spot
price (Gold-API.com + ExchangeRate-API, source and last-updated time
shown; making charge/VAT excluded). A manual price per vori for the
selected karat overrides the live price and the other karats scale
proportionally (labelled); offline cached prices are
labelled saved, never live. Amount/unit/karat/price changes
recalculate automatically.
