# My Calculator Pro

Basic + Scientific calculator (DEG/RAD, INV, ANS, percent, factorial,
BigDecimal exact arithmetic) with Finance, Health, Converter and Math
tools. Favourite, Recent, Search, History, Dark/Mid/Light/System themes.

Offline. Internet is used only for GitHub update checks. Currency rates
are offline approximate and editable — not live.

Design (v1.1): physical-calculator body — moulded casing/bezel, brand
plate, solar strip, inset LCD panel, raised 3D keys — over a rich
gradient page, icon-card tool grid, history cards and floating
bottom navigation.

Back (v1.2): returns to the previous page; exits only from Home.

v1.7 audit fixes: calculator fits one page on every screen (weighted
keys), fixed-height LCD for long expressions, copy copies the result,
± toggles the current number, backspace deletes whole tokens, safe
history reuse, tool inputs preserved, converter/currency state
separate with both currency rates validated, full tool input
validation, big-calculation lag guard, HALF_UP rounding, immediate
update popup + notification/fallback/validation, themed dialogs.

v1.8: fixed empty Home/History — plain spacer Views no longer claim
the whole page height; calculator height is computed from the real
screen (keys capped, LCD/keys always visible one page, landscape
full-screen), History/Tools start at the top with items below.

Developer: Md. Mashrafe Fardoush

## Tests
`tests/CalcEngineTest.java` — 151 JVM self-tests for arithmetic,
scientific functions, finance, health, converters and math tools.
