import { defineShikiSetup } from '@slidev/types'

export default defineShikiSetup(() => ({
  theme: {
    name: 'editorial-kotlin',
    type: 'light',
    colors: {
      'editor.background': '#f6f3ec',
      'editor.foreground': '#242521',
    },
    tokenColors: [
      { scope: ['keyword', 'storage'], settings: { foreground: '#694287' } },
      { scope: ['entity.name.function', 'support.function', 'entity.name.type'], settings: { foreground: '#174e76' } },
      { scope: 'entity.name.type.annotation', settings: { foreground: '#89451e' } },
      { scope: ['string', 'constant'], settings: { foreground: '#086643' } },
      { scope: 'comment', settings: { foreground: '#69675f', fontStyle: 'italic' } },
    ],
  },
}))
