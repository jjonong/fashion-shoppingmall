import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import App from './App.jsx'
import { AppProvider } from './AppContext.jsx'
import CursorDot from './components/CursorDot.jsx'
import SmoothScroll from './components/SmoothScroll.jsx'
import './styles/font.css'
import './styles/tokens.css'
import './styles/style.css'
import './styles/style-tokens.css'
import './styles/app.css'
import './styles/point.css'
import './styles/responsive.css'
import './styles/header.css'
import './styles/partner.css'
import './styles/stat.css'
import './styles/type.css'
import './styles/list.css'
import './styles/taste.css'
import './styles/main.css'
import './styles/motion.css'

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <BrowserRouter>
      <AppProvider>
        <App />
      </AppProvider>
      <CursorDot />
      <SmoothScroll />
    </BrowserRouter>
  </StrictMode>,
)
