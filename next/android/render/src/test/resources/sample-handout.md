# Damped free vibration

A mass $m$ on a spring of stiffness $k$ with a viscous damper $c$ obeys

$$
m\ddot{x} + c\dot{x} + kx = 0
$$

Two numbers describe the system: the **natural frequency** and the **damping ratio**.

$$
\omega_n = \sqrt{\frac{k}{m}}, \qquad \zeta = \frac{c}{2\sqrt{km}}
$$

## Three cases

- $\zeta < 1$: underdamped, the mass oscillates with a decaying amplitude
- $\zeta = 1$: critically damped, the fastest return without overshoot
- $\zeta > 1$: overdamped, a slow return without oscillation

For the underdamped case the response is

$$
x(t) = A e^{-\zeta\omega_n t}\cos(\omega_d t - \varphi), \qquad \omega_d = \omega_n\sqrt{1-\zeta^2}
$$

## Practice

:::quiz
A system has $m = 2$ kg and $k = 800$ N/m. What is $\omega_n$?
- [ ] $10$ rad/s
- [x] $20$ rad/s
- [ ] $40$ rad/s
- [ ] $400$ rad/s
> $\omega_n = \sqrt{k/m} = \sqrt{800/2} = 20$ rad/s.
:::

:::quiz
Which statements about an underdamped system are true?
- [x] It oscillates
- [ ] Its amplitude stays constant
- [x] $\omega_d < \omega_n$
> The amplitude decays as $e^{-\zeta\omega_n t}$, and $\omega_d = \omega_n\sqrt{1-\zeta^2}$ is smaller than $\omega_n$.
:::

:::quiz
With $m = 2$ kg and $k = 800$ N/m, find the damping coefficient $c$ for critical damping. Write your working below.
> $c = 2\sqrt{km} = 2\sqrt{800 \cdot 2} = 80$ N·s/m.
:::
