# Reading and annotating

## PDF

**+, Import PDF** makes a notebook whose pages are the PDF's pages. Write on them with every tool. The outline button shows the PDF's table of contents. **Export** writes a PDF with your ink on top.

## EPUB and HTML

**+, Import EPUB or HTML** (or **Import HTML folder** for a page with its own images and scripts) opens the document in a reader you can write on.

- **Write** mode: the pen draws on the page, fingers scroll.
- **Interact** mode: touches go to the page, for buttons, sliders and quizzes inside it.
- Pages run in a sandbox: no access to files or to other documents, and no network unless you turn it on for that document.
- To save battery a page is frozen when its tab is hidden, and after a minute without touch in Interact mode. Touch it to wake it.

## Handouts

A handout is a Markdown file shown as a page with real formulas and quizzes, with the full pen toolbar on top. **+, Import handout (Markdown)**.

```markdown
# Damped free vibration

The natural frequency is $\omega_n = \sqrt{k/m}$.

$$
m\ddot{x} + c\dot{x} + kx = 0
$$

:::quiz
A system has $m = 2$ kg and $k = 800$ N/m. What is $\omega_n$?
- [ ] $10$ rad/s
- [x] $20$ rad/s
> $\omega_n = \sqrt{800/2} = 20$ rad/s.
:::
```

`- [x]` marks a correct option; the line starting with `>` is the worked solution shown after checking. Choice questions are marked automatically.

## Tabs and split view

Open several documents as tabs. Long press a tab and choose **Open in split** to put two documents next to each other, for example a book and a notebook; the split can be side by side or stacked.
