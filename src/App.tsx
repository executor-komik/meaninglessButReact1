import { useEffect, useRef, useState } from 'react'
// import heroImg from './assets/hero.png'
// import reactLogo from './assets/react.svg'
// import viteLogo from './assets/vite.svg'
import './App.css'
import ApiFetcher from './components/apiFetcher/ApiFetcher'
import AnimateSomething from './components/animateSomething/AnimateSomething'
import Calculator, { CalculatorPage } from './components/calculator/Calculator'
import CapitalGainsCalculator from './components/capitalGains/CapitalGainsCalculator'
import ImageEditor from './components/imageEditor/ImageEditor'
import NegativeImageConverter from './components/negativeImageConverter/NegativeImageConverter'
import PanoramaStitcher from './components/panoramaStitcher/PanoramaStitcher'
import SendHai from './components/sendHai/SendHai'
import Trial from './components/trial/Trial'
import { App as PromiseLessons } from './promiseLessons/App'
import './promiseLessons/index.css'

const basePath = import.meta.env.BASE_URL.replace(/\/$/, '')
const TRANSCRIPTION_RESET_DELAY_MS = 2500

type SpeechRecognitionResult = {
  isFinal: boolean
  0: { transcript: string }
}

type SpeechRecognitionEventLike = {
  resultIndex: number
  results: ArrayLike<SpeechRecognitionResult>
}

type SpeechRecognitionLike = {
  continuous: boolean
  interimResults: boolean
  lang: string
  onresult: ((event: SpeechRecognitionEventLike) => void) | null
  onerror: ((event: { error: string }) => void) | null
  onend: (() => void) | null
  start: () => void
  stop: () => void
  abort: () => void
}

type SpeechRecognitionWindow = Window & {
  SpeechRecognition?: new () => SpeechRecognitionLike
  webkitSpeechRecognition?: new () => SpeechRecognitionLike
}

const getRoutePath = () => {
  const pathname = window.location.pathname
  if (basePath && pathname === basePath) return '/'
  const path = basePath && pathname.startsWith(`${basePath}/`)
    ? pathname.slice(basePath.length)
    : pathname
  return path.replace(/\/$/, '') || '/'
}

function App() {
  const [path, setPath] = useState(getRoutePath)
  const [isWaving, setIsWaving] = useState(false)
  const [ideaSearch, setIdeaSearch] = useState('')
  const [isListening, setIsListening] = useState(false)
  const [hasTranscribed, setHasTranscribed] = useState(false)
  const [voiceStatus, setVoiceStatus] = useState('')
  const transcriptRef = useRef('')
  const recognitionRef = useRef<SpeechRecognitionLike | null>(null)
  const silenceTimerRef = useRef<number | null>(null)
  const transcriptionResetTimerRef = useRef<number | null>(null)

  useEffect(() => {
    const handlePopState = () => setPath(getRoutePath())
    window.addEventListener('popstate', handlePopState)
    return () => window.removeEventListener('popstate', handlePopState)
  }, [])

  useEffect(() => () => {
    if (silenceTimerRef.current !== null) window.clearTimeout(silenceTimerRef.current)
    if (transcriptionResetTimerRef.current !== null) window.clearTimeout(transcriptionResetTimerRef.current)
    recognitionRef.current?.abort()
  }, [])

  const startTranscription = () => {
    if (isListening) {
      recognitionRef.current?.stop()
      return
    }

    const SpeechRecognition = (window as SpeechRecognitionWindow).SpeechRecognition
      ?? (window as SpeechRecognitionWindow).webkitSpeechRecognition
    if (!SpeechRecognition) {
      setVoiceStatus('Speech recognition is not supported in this browser. Try Chrome or Edge.')
      return
    }

    transcriptRef.current = ''
    setHasTranscribed(false)
    setVoiceStatus('Listening. Your browser handles speech recognition and may use its speech service to process audio.')
    const recognition = new SpeechRecognition()
    let recognitionFailed = false
    recognition.continuous = true
    recognition.interimResults = false
    recognition.lang = navigator.language || 'en-US'
    recognition.onresult = (event) => {
      for (let index = event.resultIndex; index < event.results.length; index += 1) {
        const result = event.results[index]
        if (result.isFinal) transcriptRef.current += `${result[0].transcript} `
      }

      if (transcriptRef.current.trim()) {
        if (silenceTimerRef.current !== null) window.clearTimeout(silenceTimerRef.current)
        silenceTimerRef.current = window.setTimeout(() => {
          setHasTranscribed(true)
          setVoiceStatus('Speech captured. Your transcript is hidden.')
          recognition.stop()
        }, 1400)
      }
    }
    recognition.onerror = (event) => {
      recognitionFailed = true
      if (silenceTimerRef.current !== null) window.clearTimeout(silenceTimerRef.current)
      silenceTimerRef.current = null
      setIsListening(false)
      setVoiceStatus(`Speech recognition error: ${event.error}. Please try again.`)
      recognitionRef.current = null
    }
    recognition.onend = () => {
      if (silenceTimerRef.current !== null) window.clearTimeout(silenceTimerRef.current)
      silenceTimerRef.current = null
      setIsListening(false)
      recognitionRef.current = null
      if (recognitionFailed) return
      if (transcriptRef.current.trim()) {
        setHasTranscribed(true)
        setVoiceStatus('Speech captured. Your transcript is hidden.')
      } else {
        setVoiceStatus('No speech was captured. Try again and allow microphone access.')
      }
    }
    recognitionRef.current = recognition
    try {
      recognition.start()
      setIsListening(true)
    } catch (error) {
      recognitionRef.current = null
      setVoiceStatus(error instanceof Error ? error.message : 'Could not start speech recognition.')
    }
  }

  const askOutside = async () => {
    const prompt = transcriptRef.current.trim()
    if (!prompt) {
      setVoiceStatus('Transcribe your speech first.')
      return
    }

    const chatUrl = `https://chatgpt.com/?prompt=${encodeURIComponent(prompt)}`
    const chatWindow = window.open(chatUrl, '_blank')
    if (chatWindow) chatWindow.opener = null
    const resetTranscription = () => {
      if (transcriptionResetTimerRef.current !== null) {
        window.clearTimeout(transcriptionResetTimerRef.current)
      }
      transcriptionResetTimerRef.current = window.setTimeout(() => {
        transcriptRef.current = ''
        setHasTranscribed(false)
        setVoiceStatus('')
        transcriptionResetTimerRef.current = null
      }, TRANSCRIPTION_RESET_DELAY_MS)
    }

    try {
      await navigator.clipboard.writeText(prompt)
      setVoiceStatus(
        chatWindow
          ? 'Transcript added to ChatGPT. Press Enter to send it. The text is copied as a backup.'
          : 'Transcript copied. ChatGPT could not be opened automatically; open it in a new tab, paste, then press Enter.',
      )
    } catch {
      setVoiceStatus(
        chatWindow
          ? 'Transcript added to ChatGPT. Press Enter to send it.'
          : 'ChatGPT could not be opened automatically. Please try again.',
      )
    } finally {
      resetTranscription()
    }
  }

  const navigateTo = (route: string) => {
    window.history.pushState({}, '', `${import.meta.env.BASE_URL}${route.replace(/^\//, '')}`)
    setPath(route)
  }

  const navigateHome = () => navigateTo('/')
  const navigateIdeas = () => navigateTo('/ideas')
  const navigateCalculator = () => navigateTo('/ideas/calculator')
  const navigatePromiseLessons = () => navigateTo('/ideas/promise-lessons')
  const navigateNeedHelp = () => navigateTo('/ideas/needHelp')
  const navigateEdit = () => navigateTo('/ideas/edit')
  const navigateStitch = () => navigateTo('/ideas/stitch')
  const navigateNegative = () => navigateTo('/ideas/negative')
  const navigateTrial = () => navigateTo('/ideas/trial')
  const navigateZalarm = () => navigateTo('/zalarm')
  const matchesIdeaSearch = (terms: string) =>
    terms.toLocaleLowerCase().includes(ideaSearch.trim().toLocaleLowerCase())
  const visibleIdeas = [
    'wave hello goodbye',
    'daily challenge api leetcode',
    'animate motion noice',
    'promise lessons fetch weather',
    'normal calculator maths',
    'advanced calculator tax capital gains',
    'cut split image',
    'stitch panorama images',
    'negative invert image',
    'trial short video subs gen captions subtitles speech',
    'transcribe microphone voice speech to text',
    'ask outside chatgpt prompt',
    'zalarm android alarm clock wake up',
  ].filter(matchesIdeaSearch).length

  const route = path.startsWith('/ideas/') ? path.slice('/ideas'.length) : path

  if (route === '/zalarm') return <ZalarmDownloadPage onBack={navigateIdeas} />
  if (route === '/dailyChallenge') return <DailyChallenge onBack={navigateIdeas} />
  if (route === '/noice') return <Noice onBack={navigateIdeas} />
  if (route === '/calculator') return <CalculatorPage onBack={navigateIdeas} />
  if (route === '/needHelp') return <CapitalGainsCalculator onBack={navigateIdeas} />
  if (route === '/edit') return <ImageEditor onBack={navigateIdeas} />
  if (route === '/stitch') return <PanoramaStitcher onBack={navigateIdeas} />
  if (route === '/negative') return <NegativeImageConverter onBack={navigateIdeas} />
  if (route === '/trial') return <Trial onBack={navigateIdeas} />
  if (route === '/promise-lessons') {
    return (
      <div className="promiseLessonsPage">
        <button className="page__backButton" type="button" onClick={navigateIdeas}>← Ideas</button>
        <PromiseLessons />
      </div>
    )
  }

  if (path === '/ideas') return (
    <>
      <main className="dashboard">
        <button className="page__backButton" type="button" onClick={navigateHome}>← Portfolio</button>
        <header className="dashboard__intro">
          <p className="dashboard__eyebrow">Personal playground · 13 experiments</p>
          <h1>Choose your next move.</h1>
          <p className="dashboard__subtitle">A collection of handy tools, creative experiments, and small things I&apos;m learning.</p>
        </header>

        <label className="ideasSearch">
          <span className="ideasSearch__icon" aria-hidden="true">⌕</span>
          <span className="ideasSearch__label">Find an idea</span>
          <input
            type="search"
            value={ideaSearch}
            placeholder="Try “calculator” or “image”"
            onChange={(event) => setIdeaSearch(event.target.value)}
          />
          {ideaSearch && (
            <button type="button" onClick={() => setIdeaSearch('')} aria-label="Clear idea search">×</button>
          )}
        </label>

        <section className="actionBoard" aria-label="Available actions">
          <div className="actionBoard__item actionBoard__item--top" hidden={!matchesIdeaSearch('wave hello goodbye')}>
            <span className="actionBoard__index">01</span>
            <SendHai onWave={() => setIsWaving(true)} />
          </div>
          <div className="actionBoard__item actionBoard__item--left" hidden={!matchesIdeaSearch('daily challenge api leetcode')}>
            <span className="actionBoard__index">02</span>
            <ApiFetcher />
          </div>
          <div className="actionBoard__item actionBoard__item--right" hidden={!matchesIdeaSearch('animate motion noice')}>
            <span className="actionBoard__index">03</span>
            <AnimateSomething />
          </div>
          <div className="actionBoard__item actionBoard__item--apiAgain" hidden={!matchesIdeaSearch('promise lessons fetch weather')}>
            <span className="actionBoard__index">04</span>
            <ApiFetcher label="API Again" onClick={navigatePromiseLessons} />
          </div>
          <div className="actionBoard__item actionBoard__item--calculator" hidden={!matchesIdeaSearch('normal calculator maths')}>
            <span className="actionBoard__index">05</span>
            <Calculator onOpen={navigateCalculator} />
          </div>
          <div className="actionBoard__item actionBoard__item--advancedCalculator" hidden={!matchesIdeaSearch('advanced calculator tax capital gains')}>
            <span className="actionBoard__index">06</span>
            <button className="advancedCalculator" type="button" onClick={navigateNeedHelp}>
              <span aria-hidden="true">ƒx</span>
              <span>Advanced Calculator</span>
              <span aria-hidden="true">↗</span>
            </button>
          </div>
          <div className="actionBoard__item actionBoard__item--topIdea" hidden={!matchesIdeaSearch('cut split image')}>
            <span className="actionBoard__index">07</span>
            <button className="ideaButton ideaButton--top" type="button" onClick={navigateEdit}>
              <span className="ideaButton__icon" aria-hidden="true">↑</span>
              <span>Cut</span>
            </button>
          </div>
          <div className="actionBoard__item actionBoard__item--leftIdea" hidden={!matchesIdeaSearch('stitch panorama images')}>
            <span className="actionBoard__index">08</span>
            <button className="ideaButton ideaButton--left" type="button" onClick={navigateStitch}>
              <span className="ideaButton__icon" aria-hidden="true">←</span>
              <span>Stitch</span>
            </button>
          </div>
          <div className="actionBoard__item actionBoard__item--rightIdea" hidden={!matchesIdeaSearch('negative invert image')}>
            <span className="actionBoard__index">09</span>
            <button className="ideaButton ideaButton--right" type="button" onClick={navigateNegative}>
              <span className="ideaButton__icon" aria-hidden="true">→</span>
              <span>Negative</span>
            </button>
          </div>
          <div className="actionBoard__item actionBoard__item--trial" hidden={!matchesIdeaSearch('trial short video subs gen captions subtitles speech')}>
            <span className="actionBoard__index">10</span>
            <button className="ideaButton ideaButton--trial" type="button" onClick={navigateTrial}>
              <span className="ideaButton__icon" aria-hidden="true">CC</span>
              <span>Short Video Subs Gen</span>
              <span className="ideaButton__arrow" aria-hidden="true">↗</span>
            </button>
          </div>
          <div className="actionBoard__item actionBoard__item--voiceTranscribe" hidden={!matchesIdeaSearch('transcribe microphone voice speech to text')}>
            <span className="actionBoard__index">11</span>
            <button
              className="ideaButton ideaButton--voiceTranscribe"
              type="button"
              onClick={startTranscription}
              disabled={hasTranscribed}
            >
              <span className="ideaButton__icon" aria-hidden="true">◉</span>
              <span>{isListening ? 'Listening…' : hasTranscribed ? 'Transcribed' : 'Transcribe'}</span>
            </button>
          </div>
          <div className="actionBoard__item actionBoard__item--askOutside" hidden={!matchesIdeaSearch('ask outside chatgpt prompt')}>
            <span className="actionBoard__index">12</span>
            <button
              className="ideaButton ideaButton--askOutside"
              type="button"
              onClick={askOutside}
            >
              <span className="ideaButton__icon" aria-hidden="true">↗</span>
              <span>Ask Outside</span>
            </button>
          </div>
          <div className="actionBoard__item actionBoard__item--zalarm" hidden={!matchesIdeaSearch('zalarm android alarm clock wake up')}>
            <span className="actionBoard__index">13</span>
            <button className="ideaButton ideaButton--zalarm" type="button" onClick={navigateZalarm}>
              <span className="ideaButton__icon" aria-hidden="true">◷</span>
              <span>Zalarm</span>
              <span className="ideaButton__arrow" aria-hidden="true">↗</span>
            </button>
          </div>
        </section>
        {voiceStatus && <p className="voiceStatus" role="status">{voiceStatus}</p>}
        {visibleIdeas === 0 && (
          <p className="ideasSearch__empty">No matching ideas yet. Try another search.</p>
        )}
      </main>
      {isWaving && <WavingHand onClose={() => setIsWaving(false)} />}
      {/* <section id="center">
        <div className="hero">
          <img src={heroImg} className="base" width="170" height="179" alt="" />
          <img src={reactLogo} className="framework" alt="React logo" />
          <img src={viteLogo} className="vite" alt="Vite logo" />
        </div>
        <div>
          <h1>Get started</h1>
          <p>
            Edit <code>src/App.tsx</code> and save to test <code>HMR</code>
          </p>
        </div>
        <button
          type="button"
          className="counter"
          onClick={() => setCount((count) => count + 1)}
        >
          Count is {count}
        </button>
      </section>

      <div className="ticks"></div>

      <section id="next-steps">
        <div id="docs">
          <svg className="icon" role="presentation" aria-hidden="true">
            <use href="/icons.svg#documentation-icon"></use>
          </svg>
          <h2>Documentation</h2>
          <p>Your questions, answered</p>
          <ul>
            <li>
              <a href="https://vite.dev/" target="_blank">
                <img className="logo" src={viteLogo} alt="" />
                Explore Vite
              </a>
            </li>
            <li>
              <a href="https://react.dev/" target="_blank">
                <img className="button-icon" src={reactLogo} alt="" />
                Learn more
              </a>
            </li>
          </ul>
        </div>
        <div id="social">
          <svg className="icon" role="presentation" aria-hidden="true">
            <use href="/icons.svg#social-icon"></use>
          </svg>
          <h2>Connect with us</h2>
          <p>Join the Vite community</p>
          <ul>
            <li>
              <a href="https://github.com/vitejs/vite" target="_blank">
                <svg
                  className="button-icon"
                  role="presentation"
                  aria-hidden="true"
                >
                  <use href="/icons.svg#github-icon"></use>
                </svg>
                GitHub
              </a>
            </li>
            <li>
              <a href="https://chat.vite.dev/" target="_blank">
                <svg
                  className="button-icon"
                  role="presentation"
                  aria-hidden="true"
                >
                  <use href="/icons.svg#discord-icon"></use>
                </svg>
                Discord
              </a>
            </li>
            <li>
              <a href="https://x.com/vite_js" target="_blank">
                <svg
                  className="button-icon"
                  role="presentation"
                  aria-hidden="true"
                >
                  <use href="/icons.svg#x-icon"></use>
                </svg>
                X.com
              </a>
            </li>
            <li>
              <a href="https://bsky.app/profile/vite.dev" target="_blank">
                <svg
                  className="button-icon"
                  role="presentation"
                  aria-hidden="true"
                >
                  <use href="/icons.svg#bluesky-icon"></use>
                </svg>
                Bluesky
              </a>
            </li>
          </ul>
        </div>
      </section>

      <div className="ticks"></div>
      <section id="spacer"></section> */}
    </>
  )

  return <PortfolioPage onOpenIdeas={navigateIdeas} />
}

function ZalarmDownloadPage({ onBack }: { onBack: () => void }) {
  return (
    <main className="page page--zalarm">
      <button className="page__backButton" type="button" onClick={onBack}>← Ideas</button>
      <div className="page__heading">
        <p className="page__eyebrow">Android alarm app</p>
        <h1>Wake up your way.</h1>
        <p className="page__subtitle">
          Meet Zalarm: set daily alarms, snooze when you need a few more minutes,
          and add a YouTube link for your morning.
        </p>
      </div>
      <section className="zalarmDownloadCard" aria-labelledby="zalarm-download-title">
        <div className="zalarmDownloadCard__icon" aria-hidden="true">◷</div>
        <p className="page__eyebrow">Zalarm for Android</p>
        <h2 id="zalarm-download-title">Your alarm, your rules.</h2>
        <p>Download the Android APK and install it on your device.</p>
        <a
          className="zalarmDownloadButton"
          href={`${basePath}/zalarm/Zalarm-debug.apk`}
          download="Zalarm-debug.apk"
        >
          Download APK <span aria-hidden="true">↓</span>
        </a>
        <p className="zalarmDownloadCard__note">
          Debug build · Android 8.0 or later · You may need to allow installs from this browser.
        </p>
      </section>
    </main>
  )
}

function PortfolioPage({ onOpenIdeas }: { onOpenIdeas: () => void }) {
  return (
    <main className="portfolio">
      <header className="portfolio__nav">
        <a className="portfolio__brand" href="#top">YN<span>.</span></a>
        <a className="portfolio__navLink" href="#about">About</a>
      </header>

      <section className="portfolio__hero" id="top">
        <p className="portfolio__eyebrow">Portfolio · {new Date().getFullYear()}</p>
        <p className="portfolio__hello">Hello, I&apos;m</p>
        <h1>Your Name<span>.</span></h1>
        <p className="portfolio__role">Developer · maker · curious mind</p>
        <p className="portfolio__summary">
          I enjoy turning ideas into useful, thoughtful digital experiences.
          This is a little corner of the internet where I share what I&apos;m
          learning and building.
        </p>
        <a className="portfolio__contact" href="mailto:hello@example.com">Get in touch <span>↗</span></a>
        <div className="portfolio__orbit portfolio__orbit--one" aria-hidden="true" />
        <div className="portfolio__orbit portfolio__orbit--two" aria-hidden="true" />
      </section>

      <section className="portfolio__about" id="about">
        <div>
          <p className="portfolio__eyebrow">A little about me</p>
          <h2>Building things, one idea at a time.</h2>
        </div>
        <p>
          I&apos;m a developer who likes solving problems, exploring new
          technologies, and making the web more useful. I&apos;m currently
          focused on growing my skills through hands-on projects.
        </p>
      </section>

      <section className="portfolio__focus">
        <p className="portfolio__eyebrow">What I enjoy</p>
        <div className="portfolio__focusGrid">
          <article><span>01</span><h3>Frontend craft</h3><p>Building clean, responsive interfaces.</p></article>
          <article><span>02</span><h3>Creative tools</h3><p>Making small ideas genuinely useful.</p></article>
          <article><span>03</span><h3>Always learning</h3><p>Trying, iterating, and getting better.</p></article>
        </div>
      </section>

      <footer className="portfolio__footer">
        <div>
          <p className="portfolio__eyebrow">Curious about the experiments?</p>
          <h2>Explore my ideas.</h2>
          <p className="portfolio__footerCopy">Small tools, creative experiments, and things I&apos;ve been learning.</p>
        </div>
        <button className="portfolio__ideasButton" type="button" onClick={onOpenIdeas}>
          Ideas <span aria-hidden="true">↗</span>
        </button>
      </footer>
    </main>
  )
}

function DailyChallenge({ onBack }: { onBack: () => void }) {
  const [challenge, setChallenge] = useState<Record<string, unknown> | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    fetch('https://alfa-leetcode-api.onrender.com/daily')
      .then((response) => {
        if (!response.ok) throw new Error('The challenge could not be loaded.')
        return response.json()
      })
      .then(setChallenge)
      .catch((reason: Error) => setError(reason.message))
  }, [])

  return (
    <main className="page page--challenge">
      <button className="page__backButton" type="button" onClick={onBack}>← Ideas</button>
      <div className="page__heading">
        <p className="page__eyebrow">Daily practice</p>
        <h1>Today&apos;s challenge.</h1>
        <p className="page__subtitle">A focused problem to sharpen your problem-solving muscles.</p>
      </div>
      <article className="page__card">
        {error && <p className="page__error">{error}</p>}
        {!challenge && !error && <p className="page__loading">Finding today&apos;s problem...</p>}
        {challenge && (
          <>
            <div className="page__meta"><span>LeetCode daily</span><span>{String(challenge.difficulty ?? 'Practice')}</span></div>
            <h2>{String(challenge.questionTitle ?? challenge.title ?? 'Daily Challenge')}</h2>
            <p>{String(challenge.question ?? challenge.content ?? 'Open the problem to begin today\'s practice.')}</p>
            {typeof challenge.link === 'string' && <a className="page__link" href={challenge.link} target="_blank" rel="noreferrer">Open problem ↗</a>}
          </>
        )}
      </article>
    </main>
  )
}

function Noice({ onBack }: { onBack: () => void }) {
  return (
    <main className="page page--noice">
      <button className="page__backButton page__backButton--noice" type="button" onClick={onBack}>← Ideas</button>
      <div className="page__noiceCopy"><p className="page__eyebrow">Noice mode</p><h1>Let it bounce.</h1></div>
      <div className="page__bouncer" aria-label="An infinitely bouncing shape" />
    </main>
  )
}

function WavingHand({ onClose }: { onClose: () => void }) {
  return (
    <div className="waveOverlay" role="dialog" aria-label="Waving hand">
      <button className="waveOverlay__close" type="button" onClick={onClose} aria-label="Close waving hand">×</button>
      <div className="waveOverlay__hand" aria-hidden="true">👋</div>
      <p>Have a lovely day!</p>
    </div>
  )
}

export default App
