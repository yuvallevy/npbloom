/**
 * Whether this is the user's first time using the app in this browser.
 *
 * Evaluated once at module load, before any component effects run, because NewVersionModal
 * writes 'nb_lastVersion' to local storage on mount (including on the first visit).
 */
export const isFirstVisit: boolean = !localStorage.getItem('nb_lastVersion');
