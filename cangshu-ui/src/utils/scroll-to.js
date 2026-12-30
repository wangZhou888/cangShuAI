/**
 * 平滑滚动（Pagination 用）
 */
export function scrollTo(to, duration = 500) {
  const el = document.scrollingElement || document.documentElement
  const start = el.scrollTop
  const change = to - start
  const startTime = performance.now()

  function animateScroll(currentTime) {
    const elapsed = currentTime - startTime
    const progress = Math.min(elapsed / duration, 1)
    el.scrollTop = start + change * progress
    if (progress < 1) {
      window.requestAnimationFrame(animateScroll)
    }
  }
  window.requestAnimationFrame(animateScroll)
}