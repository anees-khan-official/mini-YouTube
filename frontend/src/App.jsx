import { BrowserRouter, Link, Route, Routes } from 'react-router-dom'
import AuthProvider from './auth/AuthProvider.jsx'
import EmptyState from './components/EmptyState.jsx'
import Layout from './components/Layout.jsx'
import ProtectedRoute from './components/ProtectedRoute.jsx'
import Admin from './pages/Admin.jsx'
import AuthForm from './pages/AuthForm.jsx'
import Channel from './pages/Channel.jsx'
import Feedback from './pages/Feedback.jsx'
import ForgotPassword from './pages/ForgotPassword.jsx'
import Help from './pages/Help.jsx'
import Home from './pages/Home.jsx'
import Install from './pages/Install.jsx'
import Library from './pages/Library.jsx'
import MyVideos from './pages/MyVideos.jsx'
import Playlist from './pages/Playlist.jsx'
import Playlists from './pages/Playlists.jsx'
import Settings from './pages/Settings.jsx'
import ShortsPage from './pages/ShortsPage.jsx'
import Subscriptions from './pages/Subscriptions.jsx'
import Upload from './pages/Upload.jsx'
import VideoList from './pages/VideoList.jsx'
import Watch from './pages/Watch.jsx'
import You from './pages/You.jsx'
import GuestSession from './components/GuestSession.jsx'
import PermissionsProvider from './permissions/PermissionsProvider.jsx'
import RefreshProvider from './refresh/RefreshProvider.jsx'
import SiteProvider from './site/SiteProvider.jsx'

export default function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <SiteProvider>
        <PermissionsProvider>
        <RefreshProvider>
          <GuestSession />
          <Routes>
            <Route element={<Layout />}>
              <Route path="/" element={<Home />} />
              <Route path="/shorts" element={<ShortsPage />} />
              <Route path="/shorts/:id" element={<ShortsPage />} />
              <Route path="/recommended" element={<VideoList key="recommended" kind="recommended" />} />
              <Route path="/trending" element={<VideoList key="trending" kind="trending" />} />
              <Route path="/subscriptions" element={<ProtectedRoute><Subscriptions /></ProtectedRoute>} />
              {['history', 'liked', 'watch-later'].map((kind) => (
                <Route key={kind} path={`/${kind}`} element={<ProtectedRoute><Library key={kind} kind={kind} /></ProtectedRoute>} />
              ))}
              <Route path="/settings" element={<Settings />} />
              <Route path="/help" element={<Help />} />
              <Route path="/install" element={<Install />} />
              <Route path="/feedback" element={<ProtectedRoute><Feedback /></ProtectedRoute>} />
              <Route path="/you" element={<You />} />
              <Route path="/login" element={<AuthForm key="login" mode="login" />} />
              <Route path="/register" element={<AuthForm key="register" mode="register" />} />
              <Route path="/forgot-password" element={<ForgotPassword />} />
              <Route path="/playlists" element={<ProtectedRoute><Playlists /></ProtectedRoute>} />
              <Route path="/playlists/:id" element={<ProtectedRoute><Playlist /></ProtectedRoute>} />
              <Route path="/admin/:section?" element={<ProtectedRoute><Admin /></ProtectedRoute>} />
              <Route path="/watch/:id" element={<Watch />} />
              <Route path="/channel/:id" element={<Channel />} />
              <Route path="/upload" element={<ProtectedRoute><Upload /></ProtectedRoute>} />
              <Route path="/my-videos" element={<ProtectedRoute><MyVideos /></ProtectedRoute>} />
              <Route path="*" element={<EmptyState title="Page not found"><Link to="/" className="text-glow">Back to home</Link></EmptyState>} />
            </Route>
          </Routes>
        </RefreshProvider>
        </PermissionsProvider>
        </SiteProvider>
      </AuthProvider>
    </BrowserRouter>
  )
}
