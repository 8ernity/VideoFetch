
/**
 * yt-dlp service — wraps the yt-dlp CLI for metadata extraction and downloads.
 * Configured for maximum site compatibility with automatic proxy fallback.
 */

import https from 'https';
import http from 'http';
import tls from 'tls';
import dns from 'dns';
import fs from 'fs';
import path from 'path';
import crypto from 'crypto';
import { spawn, execSync } from 'child_process';
import os from 'os';
import { formatBytes, formatDuration } from '../utils/helpers.js';

import { fileURLToPath } from 'url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const SERVER_ROOT = path.resolve(__dirname, '../../');

let YTDLP = 'yt-dlp';
const possibleYtPaths = [
  process.env.YTDLP_PATH,
  path.join(SERVER_ROOT, 'server/bin/yt-dlp.exe'),
  path.join(process.cwd(), 'bin/yt-dlp.exe'),
  path.join(path.dirname(process.execPath), 'resources/bin/yt-dlp.exe')
].filter(Boolean);

for (const p of possibleYtPaths) {
  if (fs.existsSync(p)) {
    YTDLP = p;
    break;
  }
}
console.log(`[Init] Resolved YTDLP path: ${YTDLP}`);

let FFMPEG_PATH = 'ffmpeg'; // default
const TIMEOUT_MS = 120_000;
const PROXY = process.env.PROXY_URL || '';
const TEMP_DIR = process.env.TEMP_DIR || path.join(os.tmpdir(), 'videofetch_downloads');

// Ensure temp directory exists
if (!fs.existsSync(TEMP_DIR)) {
  try {
    fs.mkdirSync(TEMP_DIR, { recursive: true });
  } catch (e) {
    console.error('[Init] Failed to create TEMP_DIR:', e.message);
  }
}

// Auto-cleanup stale temporary files older than 30 minutes
export function cleanupTempFiles() {
  try {
    if (!fs.existsSync(TEMP_DIR)) return;
    const files = fs.readdirSync(TEMP_DIR);
    const now = Date.now();
    for (const file of files) {
      const filePath = path.join(TEMP_DIR, file);
      try {
        const stats = fs.statSync(filePath);
        if (now - stats.mtimeMs > 30 * 60 * 1000) {
          fs.unlinkSync(filePath);
          console.log(`[Cleanup] Removed stale temp file: ${file}`);
        }
      } catch (e) {}
    }
  } catch (e) {}
}

cleanupTempFiles();
setInterval(cleanupTempFiles, 15 * 60 * 1000);

// Resolve absolute FFmpeg path synchronously on startup
if (process.env.FFMPEG_PATH && fs.existsSync(process.env.FFMPEG_PATH)) {
  FFMPEG_PATH = process.env.FFMPEG_PATH;
  console.log(`[Init] Using provided FFMPEG_PATH: ${FFMPEG_PATH}`);
} else {
  try {
    const cmd = process.platform === 'win32' ? 'where ffmpeg' : 'which ffmpeg';
    const output = execSync(cmd, { encoding: 'utf8' });
    FFMPEG_PATH = output.split(/[\r\n]+/)[0].trim();
    console.log(`[Init] Resolved FFmpeg path: ${FFMPEG_PATH}`);
  } catch (e) {
    console.warn('[Init] Could not resolve FFmpeg path via CLI, using default "ffmpeg"');
    const fallback = path.join(process.env.LOCALAPPDATA || '', 'Microsoft/WinGet/Packages/Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe/ffmpeg-8.1-full_build/bin/ffmpeg.exe');
    if (fs.existsSync(fallback)) {
      FFMPEG_PATH = fallback;
      console.log(`[Init] Fallback FFmpeg resolved: ${FFMPEG_PATH}`);
    }
  }
}

/**
 * Common yt-dlp flags for maximum compatibility across all sites.
 * @param {object} opts
 * @param {boolean} opts.useProxy - force proxy usage
 */
function getBaseArgs(url, opts = {}) {
  const isYouTube = url && (url.includes('youtube.com') || url.includes('youtu.be'));
  const args = [
    '--no-warnings',
    '--quiet',
    '--no-playlist',
    '--no-check-certificates',
    '--geo-bypass',
    '--socket-timeout', '30',
    '--retries', '3',
    '--extractor-args', 'pornhub:api=0',  // Force non-PhantomJS extraction
    '--js-runtimes', 'node',              // Use Node.js for site challenges
    '--no-part',
    '--no-mtime',
    '--paths', `temp:${TEMP_DIR}`,
  ];

  // YouTube blocks downloads when a browser user-agent is sent via --user-agent.
  // Let yt-dlp use its own default UA for YouTube; use browser UA for other sites.
  if (!isYouTube) {
    args.push('--user-agent', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36');
    args.push('--add-header', 'Accept-Language:en-US,en;q=0.9');
  }

  if (url) {
    if (!isYouTube) {
      args.push('--referer', url);
    }
    if (isYouTube) {
      args.push('--extractor-args', `youtube:player_client=android_vr,mweb,ios,default`);
    }
  }

  const proxy = opts.useProxy ? (PROXY || 'auto') : PROXY;
  if (proxy) {
    args.push('--proxy', proxy);
  }


  const defaultCookiesPath = path.resolve(SERVER_ROOT, 'cookies.txt');
  const envCookiesPath = process.env.COOKIES_FILE ? path.resolve(process.env.COOKIES_FILE) : null;
  
  if (envCookiesPath) {
    console.log(`[yt-dlp] Checking COOKIES_FILE env path: ${envCookiesPath} - Exists? ${fs.existsSync(envCookiesPath)}`);
  }

  const cookiesFile = (envCookiesPath && fs.existsSync(envCookiesPath)) ? envCookiesPath
    : (fs.existsSync(defaultCookiesPath) ? defaultCookiesPath : null);

  if (cookiesFile) {
    console.log(`[yt-dlp] Using cookies file: ${cookiesFile}`);
    args.push('--cookies', cookiesFile);
  } else {
    console.log(`[yt-dlp] NO COOKIES FILE FOUND. YouTube downloads may fail with 403/429 if on a datacenter IP.`);
  }

  return args;
}

/**
 * Run yt-dlp with given args and return { stdout, stderr, code }.
 */
function runYtdlp(args) {
  return new Promise((resolve, reject) => {
    const env = { ...process.env };
    // Ensure yt-dlp can find the node runtime for JS challenges
    const nodeDir = path.dirname(process.execPath);
    
    // Windows path can be 'Path' or 'PATH', we need to find the right one
    const pathKey = Object.keys(env).find(k => k.toLowerCase() === 'path') || 'PATH';
    const currentPath = env[pathKey] || '';
    
    if (!currentPath.includes(nodeDir)) {
      env[pathKey] = `${nodeDir}${path.delimiter}${currentPath}`;
    }

    const proc = spawn(YTDLP, args, { 
      cwd: TEMP_DIR,
      env
    });

    let stdout = '';
    let stderr = '';
    const timer = setTimeout(() => {
      proc.kill('SIGTERM');
      reject(new Error('Request timed out. The site may be slow, geo-blocked, or unreachable from your network.'));
    }, TIMEOUT_MS);

    proc.stdout.on('data', (chunk) => { stdout += chunk; });
    proc.stderr.on('data', (chunk) => { stderr += chunk; });

    proc.on('close', (code) => {
      clearTimeout(timer);
      resolve({ stdout, stderr, code });
    });

    proc.on('error', (err) => {
      clearTimeout(timer);
      reject(err);
    });
  });
}

/**
 * Fetch video metadata and available formats.
 * Automatically retries with proxy if direct connection fails due to ISP block.
 * @param {string} url
 * @returns {Promise<object>}
 */
export async function getVideoInfo(url, opts = {}) {
  try {
    // Try the native yt-dlp method first
    return await attemptGetInfo(url, opts.useProxy);
  } catch (err) {
    // If native yt-dlp fails for PornHub, use the custom scraper as a fallback
    if (url.includes('pornhub')) {
      try {
        console.log('[PornHub] Native yt-dlp failed, using custom fallback...');
        return await customExtractor(url, 'age_verified=1; accessAgeDisclaimerPH=1; is_adult=1');
      } catch (customErr) {
        console.log('[PornHub] Custom fallback also failed:', customErr.message);
      }
    }
    
    // If it's not PornHub but still failed, try custom extractor as a last resort
    if (!url.includes('pornhub')) {
      try {
        return await customExtractor(url);
      } catch (customErr) {}
    }

    // Connection error retry logic
    if (isConnectionError(err.message) && PROXY && !opts.useProxy) {
      console.log(`[yt-dlp] Connection failed, retrying via proxy for: ${url}`);
      try {
        return await attemptGetInfo(url, true);
      } catch (proxyErr) {
        throw proxyErr;
      }
    }
    throw err;
  }
}

/**
 * Attempt to get video info, optionally through a proxy.
 */
async function attemptGetInfo(url, useProxy) {
  const args = [
    ...getBaseArgs(url, { useProxy }),
    '--dump-json',
    '--no-download',
    url,
  ];

  let result;
  try {
    result = await runYtdlp(args);
  } catch (err) {
    if (err.code === 'ENOENT') {
      const tempExists = fs.existsSync(TEMP_DIR);
      throw new Error(`yt-dlp is not installed or not found on PATH. Executable: ${YTDLP}. TempDir: ${TEMP_DIR} (exists: ${tempExists}). EnvPath: ${process.env.YTDLP_PATH}`);
    }
    throw err;
  }

  if (result.code !== 0) {
    const errorMsg = result.stderr.toLowerCase();
    const isYouTube = url.includes('youtube.com') || url.includes('youtu.be');

    // Automatic fallback for YouTube datacenter IP bot/auth/429 blocks on hosts like Render
    if (isYouTube && (errorMsg.includes('429') || errorMsg.includes('too many requests') || errorMsg.includes('sign in') || errorMsg.includes('bot') || errorMsg.includes('cookies') || errorMsg.includes('authentication') || errorMsg.includes('confirm you'))) {
      console.log('[yt-dlp] Cloud IP 429/bot block detected on YouTube, using fast oEmbed fallback...');
      try {
        return await getYtOembedFallback(url);
      } catch (oembedErr) {
        console.log('[yt-dlp] oEmbed fallback failed:', oembedErr.message);
      }
    }

    if (
      errorMsg.includes('unable to extract') || 
      errorMsg.includes('unsupported url') ||
      errorMsg.includes('unable to download webpage') ||
      errorMsg.includes('unable to download api page') ||
      errorMsg.includes('phantomjs')
    ) {
      console.log('[yt-dlp] Native extraction failed, attempting custom fallback...');
      try {
        const customResult = await customExtractor(url, 'age_verified=1; accessAgeDisclaimerPH=1; is_adult=1');
        return customResult;
      } catch (customErr) {
        console.log('[yt-dlp] Custom extractor fallback failed:', customErr.message);
      }
    }
    throw new Error(parseError(result.stderr));
  }

  try {
    const raw = JSON.parse(result.stdout);
    return formatInfo(raw);
  } catch {
    throw new Error('Failed to parse video metadata.');
  }
}

/**
 * Stream data from a given HTTPS URL directly into the client response,
 * bypassing DNS/SNI blocks for targeted domains and supporting redirections.
 */
function streamHttpsUrl(targetUrl, headers, res, onHeaders, redirectCount = 0) {
  return new Promise((resolve, reject) => {
    if (redirectCount > 5) {
      return reject(new Error('Too many redirects'));
    }

    const requestOptions = {
      headers,
      rejectUnauthorized: false
    };

    if (isBypassTarget(targetUrl)) {
      requestOptions.servername = '';
      requestOptions.lookup = secureDnsLookup;
    }

    https.get(targetUrl, requestOptions, (dlRes) => {
      if (dlRes.statusCode >= 300 && dlRes.statusCode < 400 && dlRes.headers.location) {
        let redirectUrl = dlRes.headers.location;
        if (!redirectUrl.startsWith('http')) {
          redirectUrl = new URL(redirectUrl, new URL(targetUrl).origin).href;
        }
        console.log(`[Redirect] Following download redirect to: ${redirectUrl}`);
        return streamHttpsUrl(redirectUrl, headers, res, onHeaders, redirectCount + 1).then(resolve).catch(reject);
      }

      if (dlRes.statusCode >= 400) {
        const err = new Error(`Server returned status ${dlRes.statusCode}`);
        err.statusCode = dlRes.statusCode;
        return reject(err);
      }

      // Forward response status code (e.g. 206 Partial Content or 200 OK)
      res.statusCode = dlRes.statusCode;

      if (dlRes.headers['content-length']) {
        res.setHeader('Content-Length', dlRes.headers['content-length']);
      }
      if (dlRes.headers['content-type']) {
        res.setHeader('Content-Type', dlRes.headers['content-type']);
      }
      if (dlRes.headers['content-range']) {
        res.setHeader('Content-Range', dlRes.headers['content-range']);
      }
      if (dlRes.headers['accept-ranges']) {
        res.setHeader('Accept-Ranges', dlRes.headers['accept-ranges']);
      }
      
      onHeaders();
      // Increase stream pipe buffer to 1 MB to prevent TCP window bottleneck and streaming lag
      dlRes.pipe(res, { end: true });

      dlRes.on('end', () => resolve());
      dlRes.on('error', reject);
      res.on('close', () => {
        dlRes.destroy();
      });
    }).on('error', reject);
  });
}

/**
 * Download a video format and stream it to the client.
 * Simple, direct pipe for maximum reliability.
 */
export function streamDownload(url, formatId, type, res, onHeaders, useProxy = false, opts = null) {
  return new Promise(async (resolve, reject) => {
    if (!fs.existsSync(TEMP_DIR)) {
      try { fs.mkdirSync(TEMP_DIR, { recursive: true }); } catch (e) {}
    }
    let isAudioOnly = type === 'audio-only' || (formatId && formatId.startsWith('audio_'));
    let audioBitrate = '320k';
    let targetFormat = formatId || 'best';

    // Parse composite format_id like "320k|custom_direct_url|https://..." or "320k|1080p"
    if (formatId && /^\d+k\|/.test(formatId)) {
      isAudioOnly = true;
      const firstPipe = formatId.indexOf('|');
      audioBitrate = formatId.substring(0, firstPipe);
      targetFormat = formatId.substring(firstPipe + 1);
    }

    const ext = isAudioOnly ? 'mp3' : 'mp4';
    const tempId = crypto.randomBytes(8).toString('hex');
    const tempFile = path.join(TEMP_DIR, `vfetch_${tempId}.${ext}`);
    
    let hasError = false;
    let ytError = '';
    let needsPostTrim = false;

    // 1. Prepare download arguments
    const isDirectUrl = targetFormat.startsWith('custom_direct_url|');
    const isYouTube = url.includes('youtube.com') || url.includes('youtu.be');
    
    if (!isDirectUrl && !isAudioOnly && isYouTube) {
      if (targetFormat.includes('-')) {
        targetFormat = targetFormat.split('-')[0];
      }
      if (!targetFormat.includes('+') && targetFormat !== '18' && targetFormat !== '22') {
        const isStandardRes = /^(2160|1440|1080|720|480|360|240)p?$/i.test(targetFormat);
        if (isStandardRes) {
          const reqHeight = parseInt(targetFormat.replace(/\D/g, ''), 10);
          targetFormat = `bestvideo[height<=${reqHeight}]+bestaudio/best[height<=${reqHeight}]/best`;
        } else if (/^\d+$/.test(targetFormat)) {
          // Raw yt-dlp format code (e.g. 137, 299, 313, 301)
          targetFormat = `${targetFormat}+140/${targetFormat}+bestaudio/bestvideo+bestaudio/best`;
        } else {
          targetFormat = `bestvideo+bestaudio/best`;
        }
      }
    }

    // Determine if we can stream directly to stdout on-the-fly
    const canStreamDirect = !isDirectUrl && (!opts || (opts.start == null && opts.end == null)) && (isAudioOnly || !targetFormat.includes('+'));

    let ytProc;
    if (isDirectUrl) {
      const parts = targetFormat.split('|');
      const directUrl = parts[1];
      const cookies = parts[2] || '';
      const headers = {
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36',
        'Referer': url,
        // Sites behind Bunny Shield (e.g. Pimpbunny) return 403 unless the
        // request looks like a browser media request and sends Accept-Language.
        'Accept': '*/*',
        'Accept-Language': 'en-US,en;q=0.9'
      };
      if (cookies) {
        headers['Cookie'] = cookies;
      }

      if (!isAudioOnly && (!opts || (opts.start == null && opts.end == null))) {
        console.log(`[Process] Streaming direct URL on-the-fly: ${directUrl.substring(0, 60)}...`);
        if (opts && opts.range) {
          headers['Range'] = opts.range;
        }
        try {
          await streamHttpsUrl(directUrl, headers, res, onHeaders);
          return resolve();
        } catch (err) {
          console.error('[Process] Direct stream failed:', err.message);
          return reject(err);
        }
      } else {
        // Efficient partial download: spin up a local reverse proxy so FFmpeg can
        // use HTTP Range requests to download ONLY the bytes it needs for the trim.
        console.log(`[Process] Partial download via proxy+FFmpeg for trim: ${formatSeconds(opts.start)} → ${formatSeconds(opts.end)}`);
        
        let proxyServer = null;
        let resolvedCdnUrl = directUrl; // Will be updated after following redirects
        
        try {
          // Step 1: Follow redirects to get the final CDN URL (redirects can't be followed per-range)
          resolvedCdnUrl = await resolveRedirects(directUrl, headers);
          console.log(`[Process] Resolved CDN URL: ${resolvedCdnUrl.substring(0, 80)}...`);
          
          // Step 2: Start a local reverse proxy that forwards Range requests through SNI bypass
          proxyServer = await createRangeProxy(resolvedCdnUrl, headers);
          const proxyUrl = `http://127.0.0.1:${proxyServer.address().port}/video.mp4`;
          console.log(`[Process] Range proxy listening at: ${proxyUrl}`);
          
          // Step 3: Use FFmpeg with the proxy URL — it will send Range requests to seek efficiently
          const trimmedTempFile = path.join(TEMP_DIR, `vfetch_trimmed_${tempId}.${ext}`);
          const ffArgs = ['-hide_banner', '-loglevel', 'error'];

          if (opts && opts.start != null && opts.end != null) {
            const start = formatSeconds(opts.start);
            const duration = formatSeconds(opts.end - opts.start);
            ffArgs.push('-ss', start, '-i', proxyUrl, '-to', duration, '-avoid_negative_ts', 'make_zero');
          } else {
            ffArgs.push('-i', proxyUrl);
          }

          if (isAudioOnly) {
            ffArgs.push('-vn', '-acodec', 'libmp3lame', '-b:a', audioBitrate, '-y', trimmedTempFile);
          } else {
            ffArgs.push('-c', 'copy', '-movflags', '+faststart', '-y', trimmedTempFile);
          }

          console.log(`[Process] FFmpeg processing via Range proxy (Audio: ${isAudioOnly ? audioBitrate : 'No'})...`);
          
          await new Promise((resolveFF, rejectFF) => {
            const ffProc = spawn(FFMPEG_PATH, ffArgs, { cwd: TEMP_DIR, stdio: ['ignore', 'ignore', 'pipe'] });
            let ffError = '';
            ffProc.stderr.on('data', (d) => { ffError += d.toString(); });
            
            ffProc.on('close', (code) => {
              if (code !== 0) {
                console.error('[Process] FFmpeg Range proxy stderr:', ffError);
                const tail = ffError.trim().slice(-400) || 'No error output';
                rejectFF(new Error(`FFmpeg trim failed (code ${code}): ${tail}`));
              } else {
                resolveFF();
              }
            });
            ffProc.on('error', rejectFF);
          });
          
          // Step 4: Stream the trimmed file to the client
          proxyServer.close();
          proxyServer = null;
          
          if (!fs.existsSync(trimmedTempFile)) {
            return reject(new Error('FFmpeg completed but output file is missing.'));
          }
          
          const stats = fs.statSync(trimmedTempFile);
          res.setHeader('Content-Length', stats.size);
          onHeaders();
          
          const fileStream = fs.createReadStream(trimmedTempFile);
          fileStream.pipe(res);
          
          const cleanup = () => {
            fileStream.unpipe(res);
            fileStream.destroy();
            setTimeout(() => {
              if (fs.existsSync(trimmedTempFile)) {
                try { fs.unlinkSync(trimmedTempFile); } catch (e) {}
              }
            }, 100);
          };
          
          fileStream.on('end', () => { cleanup(); resolve(); });
          fileStream.on('error', (err) => { cleanup(); reject(err); });
          res.on('close', cleanup);
          
        } catch (err) {
          if (proxyServer) { try { proxyServer.close(); } catch (e) {} }
          if (fs.existsSync(tempFile)) { try { fs.unlinkSync(tempFile); } catch (e) {} }
          console.error('[Process] Proxy-based trim failed:', err.message);
          return reject(err);
        }
      }
      return;
    }

    console.log(`[Process] Buffering to file: ${tempFile}`);
    const ytArgs = [
      ...getBaseArgs(url, { useProxy }),
      '-f', targetFormat,
      ...(isYouTube ? [] : ['--concurrent-fragments', '4']),
      '--fragment-retries', '10',
      '--no-part',
      '-o', tempFile,
      '--ffmpeg-location', FFMPEG_PATH
    ];

      if (isAudioOnly) {
        ytArgs.push('-x', '--audio-format', 'mp3', '--audio-quality', '5');
      } else {
        // Merge video+audio into MP4 container (no slow re-encoding needed since we request H.264)
        ytArgs.push('--merge-output-format', 'mp4');
      }

      // For merge formats (video+audio with '+'), --download-sections causes ffmpeg to
      // access YouTube CDN URLs directly which returns 403. Instead, download full video
      // then trim with ffmpeg locally as a post-processing step.
      const hasTrim = opts && opts.start != null && opts.end != null;
      const isMergeFormat = targetFormat.includes('+');
      needsPostTrim = hasTrim && isMergeFormat;

      if (hasTrim && !isMergeFormat) {
        // Single-stream format: --download-sections works directly
        const start = formatSeconds(opts.start);
        const end = formatSeconds(opts.end);
        ytArgs.push('--download-sections', `*${start}-${end}`);
        ytArgs.push('--force-keyframes-at-cuts');
      }
      // If needsPostTrim is true, we download the full video first and trim after
      
      ytArgs.push(url);
      console.log(`[Process] Executing: yt-dlp ${ytArgs.join(' ')}`);
      ytProc = spawn(YTDLP, ytArgs, { cwd: TEMP_DIR, stdio: ['ignore', 'ignore', 'pipe'] });

    ytProc.stderr.on('data', (d) => {
      ytError += d.toString();
    });

    ytProc.on('close', async (code) => {
      if (code !== 0) {
        hasError = true;
        const errMsg = parseError(ytError);
        console.error(`[yt-dlp] Download failed with code ${code}. Error: ${errMsg}`);
        if (fs.existsSync(tempFile)) fs.unlinkSync(tempFile);
        return reject(new Error(errMsg));
      }

      if (!fs.existsSync(tempFile)) {
        return reject(new Error('Download completed but output file is missing.'));
      }

      // Post-download trim for merge format downloads (avoids YouTube CDN 403 with --download-sections)
      if (needsPostTrim) {
        const trimmedFile = tempFile.replace(/(\.\w+)$/, '_trimmed$1');
        const startTime = formatSeconds(opts.start);
        const duration = formatSeconds(opts.end - opts.start);
        const ffArgs = ['-hide_banner', '-loglevel', 'error', '-ss', startTime, '-i', tempFile, '-t', duration, '-c', 'copy', '-avoid_negative_ts', 'make_zero', '-movflags', '+faststart', '-y', trimmedFile];
        console.log(`[Process] Post-trim: ${startTime} → ${formatSeconds(opts.end)} (${duration}s)`);
        
        try {
          await new Promise((resolveFF, rejectFF) => {
            const ffProc = spawn(FFMPEG_PATH, ffArgs, { cwd: TEMP_DIR, stdio: ['ignore', 'ignore', 'pipe'] });
            let ffError = '';
            ffProc.stderr.on('data', (d) => { ffError += d.toString(); });
            ffProc.on('close', (ffCode) => {
              if (ffCode !== 0) {
                console.error('[Process] FFmpeg post-trim stderr:', ffError);
                const tail = ffError.trim().slice(-400) || 'No error output';
                rejectFF(new Error(`FFmpeg trim failed (code ${ffCode}): ${tail}`));
              } else resolveFF();
            });
            ffProc.on('error', rejectFF);
          });
          // Replace original with trimmed version
          if (fs.existsSync(tempFile)) fs.unlinkSync(tempFile);
          fs.renameSync(trimmedFile, tempFile);
          console.log(`[Process] Post-trim complete: ${tempFile}`);
        } catch (trimErr) {
          console.error('[Process] Post-trim failed:', trimErr.message);
          if (fs.existsSync(trimmedFile)) try { fs.unlinkSync(trimmedFile); } catch {}
          if (fs.existsSync(tempFile)) try { fs.unlinkSync(tempFile); } catch {}
          return reject(trimErr);
        }
      }

      // 2. Stream the completed file
      try {
        const stats = fs.statSync(tempFile);
        const totalSize = stats.size;

        if (totalSize < 500) {
          if (fs.existsSync(tempFile)) fs.unlinkSync(tempFile);
          return reject(new Error('Downloaded file is invalid or corrupt (size < 500 bytes).'));
        }

        // Set headers with correct content length
        res.setHeader('Content-Length', totalSize);
        onHeaders();

        const fileStream = fs.createReadStream(tempFile);
        fileStream.pipe(res);

        const cleanup = () => {
          fileStream.unpipe(res);
          fileStream.destroy();
          // Small delay to ensure Windows releases the lock
          setTimeout(() => {
            if (fs.existsSync(tempFile)) {
              try { fs.unlinkSync(tempFile); } catch (e) {
                console.warn(`[Cleanup] Could not delete temp file (likely locked): ${tempFile}`);
              }
            }
          }, 100);
        };

        fileStream.on('end', () => {
          cleanup();
          resolve();
        });

        fileStream.on('error', (err) => {
          console.error('[File Stream Error]', err);
          cleanup();
          reject(err);
        });

        res.on('close', cleanup);
      } catch (err) {
        if (fs.existsSync(tempFile)) {
          try { fs.unlinkSync(tempFile); } catch {}
        }
        reject(err);
      }
    });

    ytProc.on('error', (err) => {
      if (fs.existsSync(tempFile)) fs.unlinkSync(tempFile);
      reject(err);
    });
  });
}



/**
 * Quick HEAD request to verify if a direct link is still valid.
 */
function validateDirectLink(directUrl, referer, cookies) {
  return new Promise((resolve, reject) => {
    console.log(`[Stream] Validating link: ${directUrl.substring(0, 100)}...`);
    const options = {
      method: 'GET', // Some video servers block HEAD
      headers: {
        'Referer': referer,
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36',
        'Accept': '*/*',
        'Accept-Language': 'en-US,en;q=0.9',
        'Cookie': cookies
      },
      timeout: 10000
    };

    const req = https.request(directUrl, options, (res) => {
      if (res.statusCode >= 400) {
        const err = new Error(`Link validation failed with status ${res.statusCode}`);
        err.statusCode = res.statusCode;
        reject(err);
      } else {
        resolve();
      }
      req.destroy(); // Abort after headers
    });

    req.on('error', reject);
    req.on('timeout', () => {
      req.destroy();
      reject(new Error('Link validation timed out'));
    });
    req.end();
  });
}

/* ───────── helpers ───────── */

/**
 * Follow HTTPS redirects (3xx) to resolve the final CDN URL.
 * Uses SNI bypass for targeted domains.
 */
function resolveRedirects(targetUrl, headers, redirectCount = 0) {
  return new Promise((resolve, reject) => {
    if (redirectCount > 8) return reject(new Error('Too many redirects'));

    const requestOptions = { headers, method: 'HEAD', rejectUnauthorized: false };
    if (isBypassTarget(targetUrl)) {
      requestOptions.servername = '';
      requestOptions.lookup = secureDnsLookup;
    }

    const req = https.request(targetUrl, requestOptions, (res) => {
      req.destroy();
      if (res.statusCode >= 300 && res.statusCode < 400 && res.headers.location) {
        let redirectUrl = res.headers.location;
        if (!redirectUrl.startsWith('http')) {
          redirectUrl = new URL(redirectUrl, new URL(targetUrl).origin).href;
        }
        return resolveRedirects(redirectUrl, headers, redirectCount + 1).then(resolve).catch(reject);
      }
      resolve(targetUrl);
    });
    req.on('error', reject);
    req.on('timeout', () => { req.destroy(); reject(new Error('Redirect resolve timed out')); });
    req.setTimeout(10000);
    req.end();
  });
}

/**
 * Create a temporary local HTTP server that acts as a reverse proxy to a CDN URL,
 * transparently forwarding HTTP Range headers through our SNI-bypass layer.
 * This allows FFmpeg to perform efficient HTTP seeking (partial downloads).
 * @returns {Promise<http.Server>}
 */
function createRangeProxy(cdnUrl, cdnHeaders) {
  return new Promise((resolve, reject) => {
    const server = http.createServer((req, res) => {
      const proxyHeaders = { ...cdnHeaders };

      // Forward Range header from FFmpeg
      if (req.headers.range) {
        proxyHeaders['Range'] = req.headers.range;
      }

      const requestOptions = {
        headers: proxyHeaders,
        rejectUnauthorized: false
      };
      if (isBypassTarget(cdnUrl)) {
        requestOptions.servername = '';
        requestOptions.lookup = secureDnsLookup;
      }

      https.get(cdnUrl, requestOptions, (cdnRes) => {
        // Forward status code and relevant headers back to FFmpeg
        const fwdHeaders = {};
        if (cdnRes.headers['content-length']) fwdHeaders['Content-Length'] = cdnRes.headers['content-length'];
        if (cdnRes.headers['content-type']) fwdHeaders['Content-Type'] = cdnRes.headers['content-type'];
        if (cdnRes.headers['content-range']) fwdHeaders['Content-Range'] = cdnRes.headers['content-range'];
        if (cdnRes.headers['accept-ranges']) fwdHeaders['Accept-Ranges'] = cdnRes.headers['accept-ranges'];

        res.writeHead(cdnRes.statusCode, fwdHeaders);
        cdnRes.pipe(res);

        cdnRes.on('error', () => { res.end(); });
        res.on('close', () => { cdnRes.destroy(); });
      }).on('error', (err) => {
        console.error('[Range Proxy] CDN request error:', err.message);
        if (!res.headersSent) {
          res.writeHead(502);
        }
        res.end();
      });
    });

    server.listen(0, '127.0.0.1', () => {
      console.log(`[Range Proxy] Started on port ${server.address().port}`);
      resolve(server);
    });

    server.on('error', reject);
  });
}

/**
 * Convert seconds to HH:MM:SS for yt-dlp --download-sections syntax.
 */
function formatSeconds(totalSeconds) {
  const h = Math.floor(totalSeconds / 3600);
  const m = Math.floor((totalSeconds % 3600) / 60);
  const s = Math.floor(totalSeconds % 60);
  const pad = (n) => String(n).padStart(2, '0');
  return `${pad(h)}:${pad(m)}:${pad(s)}`;
}


/**
 * Check if the error is a network/connection failure (ISP block, timeout, etc.)
 */
function isConnectionError(msg) {
  const patterns = [
    'WinError 10060', 'WinError 10061',
    'Connection timed out', 'timed out',
    'Connection refused', 'Connection reset',
    'Network is unreachable',
    'Unable to download webpage',
    'getaddrinfo failed',
    'Name or service not known',
  ];
  return patterns.some((p) => msg.includes(p));
}

/**
 * Parse yt-dlp stderr into a user-friendly error message.
 */
function parseError(stderr) {
  const s = stderr || '';

  if (s.includes('Unsupported URL'))
    return 'This URL is not supported by yt-dlp. Check that the URL is correct.';
  if (s.includes('Private video'))
    return 'This video is private and cannot be accessed.';
  if (s.includes('Video unavailable'))
    return 'This video is unavailable or has been removed.';
  if (s.includes('Sign in') || s.includes('login') || s.includes('cookies'))
    return 'This video requires authentication. Try providing a cookies file via COOKIES_FILE env var.';
  if (s.includes('age') && s.includes('restricted'))
    return 'This video is age-restricted. A cookies file from a logged-in browser session may be needed.';
  if (s.includes('geo') || s.includes('not available in your country'))
    return 'This video is geo-restricted and not available from your region. Try using a proxy (PROXY_URL env var).';
  if (s.includes('copyright'))
    return 'This video was removed due to a copyright claim.';
  if (s.includes('WinError 10060') || s.includes('Connection timed out') || s.includes('timed out'))
    return 'Connection timed out — the site may be blocked by your ISP. Set PROXY_URL in .env or use a VPN.';
  if (s.includes('WinError 10061') || s.includes('Connection refused'))
    return 'Connection refused by the server. The site may be down.';
  if (s.includes('Name or service not known') || s.includes('getaddrinfo failed'))
    return 'Could not resolve the hostname. Check the URL or your internet connection.';
  if (s.includes('HTTP Error 403') || s.includes('403'))
    return 'Access forbidden (HTTP 403). The site may be blocking automated access. Try using a proxy or providing cookies from a browser session.';
  if (s.includes('HTTP Error 404') || s.includes('404'))
    return 'Video not found (HTTP 404). The URL may be incorrect or the content was removed.';
  if (s.includes('HTTP Error 429') || s.includes('429') || s.toLowerCase().includes('too many requests'))
    return 'The video host temporarily rate-limited requests from this server IP (HTTP 429). Please wait a minute or try another video link.';

  // Fallback: show a cleaned-up version of stderr
  const cleaned = s.replace(/^ERROR:\s*/im, '').trim();
  return cleaned.length > 0 && cleaned.length < 300
    ? cleaned
    : 'Failed to fetch video information. The URL may be invalid or the site unsupported.';
}

/* ───────── info formatting ───────── */

function formatInfo(raw) {
  const formats = (raw.formats || [])
    .filter((f) => f.url && (f.vcodec !== 'none' || f.acodec !== 'none'))
    .map((f) => {
      const isAudioOnly = f.vcodec === 'none' && f.acodec !== 'none';
      return {
        format_id: f.format_id,
        url: f.url,
        manifest_url: f.manifest_url,
        http_headers: f.http_headers,
        cookies: f.cookies,
        ext: isAudioOnly ? 'mp3' : 'mp4',
        quality: f.format_note || f.quality || 'Unknown',
        height: f.height || null,
        resolution: f.resolution || (f.width && f.height ? `${f.width}x${f.height}` : null),
        fps: f.fps || null,
        filesize: f.filesize || f.filesize_approx || null,
        filesize_label: formatBytes(f.filesize || f.filesize_approx),
        vcodec: f.vcodec !== 'none' ? f.vcodec : null,
        acodec: f.acodec !== 'none' ? f.acodec : null,
        type: f.vcodec !== 'none'
          ? 'video+audio'
          : 'audio-only',
      };
    });

  const deduped = deduplicateFormats(formats);

  return {
    title: raw.title || 'Untitled',
    thumbnail: raw.thumbnail || null,
    duration: raw.duration || null,
    duration_label: formatDuration(raw.duration),
    uploader: raw.uploader || raw.channel || 'Unknown',
    view_count: raw.view_count || null,
    upload_date: raw.upload_date || null,
    webpage_url: raw.webpage_url || null,
    extractor: raw.extractor || 'unknown',
    formats: deduped,
  };
}

function deduplicateFormats(formats) {
  const seen = new Map();
  for (const f of formats) {
    let parsedHeight = f.height;
    if (!parsedHeight) {
      if (f.resolution && typeof f.resolution === 'string') {
        const match = f.resolution.match(/(\d+)p|x(\d+)/i);
        if (match) parsedHeight = parseInt(match[1] || match[2], 10);
      }
    }
    if (!parsedHeight && f.quality && typeof f.quality === 'string') {
      const match = f.quality.match(/(\d+)p/i);
      if (match) parsedHeight = parseInt(match[1], 10);
    }
    const heightKey = parsedHeight || (f.resolution || f.quality || 'unknown').toString().replace(/\D/g, '').substring(0, 4) || '0';
    const key = `${f.ext}-${heightKey}-${f.type}`;
    const existing = seen.get(key);
    if (!existing) {
      seen.set(key, f);
    } else {
      // Prefer H.264 (avc1) over VP9/AV1 for universal device compatibility
      const existingIsH264 = existing.vcodec && existing.vcodec.startsWith('avc1');
      const newIsH264 = f.vcodec && f.vcodec.startsWith('avc1');
      if (newIsH264 && !existingIsH264) {
        seen.set(key, f);
      } else if (!existingIsH264 && !newIsH264 && (f.filesize || f.filesize_approx) > (existing.filesize || existing.filesize_approx || 0)) {
        seen.set(key, f);
      } else if (existingIsH264 && newIsH264 && (f.filesize || f.filesize_approx) > (existing.filesize || existing.filesize_approx || 0)) {
        seen.set(key, f);
      }
    }
  }
  const arr = [...seen.values()];
  arr.sort((a, b) => {
    const typeOrder = { 'video+audio': 0, 'audio-only': 1 };
    const ta = typeOrder[a.type] ?? 2;
    const tb = typeOrder[b.type] ?? 2;
    if (ta !== tb) return ta - tb;
    const ra = a.height || parseInt(String(a.resolution || '').replace(/\D/g, '')) || 0;
    const rb = b.height || parseInt(String(b.resolution || '').replace(/\D/g, '')) || 0;
    return rb - ra;
  });
  return arr;
}

/**
 * Recursively decode Astro island serialized props ([0, scalar/obj] / [1, array]).
 */
function decodeAstroValue(value) {
  if (Array.isArray(value)) {
    if (value.length === 2 && (value[0] === 0 || value[0] === 1)) {
      const payload = value[1];
      if (value[0] === 1 && Array.isArray(payload)) {
        return payload.map(decodeAstroValue);
      }
      return decodeAstroValue(payload);
    }
    return value.map(decodeAstroValue);
  }
  if (value && typeof value === 'object') {
    const out = {};
    for (const [k, v] of Object.entries(value)) {
      out[k] = decodeAstroValue(v);
    }
    return out;
  }
  return value;
}

/**
 * Extract and decode props from <astro-island props="..."> tags in HTML.
 */
function extractAstroProps(html) {
  const props = {};
  const tagRegex = /<astro-island\b[^>]*\bprops=(["'])([\s\S]*?)\1/gi;
  let match;
  while ((match = tagRegex.exec(html)) !== null) {
    const unescaped = match[2]
      .replace(/&quot;/g, '"')
      .replace(/&#0*34;/g, '"')
      .replace(/&#0*39;/g, "'")
      .replace(/&#x27;/gi, "'")
      .replace(/&lt;/g, '<')
      .replace(/&gt;/g, '>')
      .replace(/&amp;/g, '&');
    try {
      const parsed = JSON.parse(unescaped);
      if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
        for (const [k, v] of Object.entries(parsed)) {
          props[k] = decodeAstroValue(v);
        }
      }
    } catch {
      // Ignore malformed astro-island props
    }
  }
  return props;
}

/**
 * KVS (Kernel Video Sharing) URL hash decoding.
 * Ported from yt-dlp's _kvs_get_license_token / _kvs_get_real_url.
 * These sites obfuscate video URLs with function/0/ prefix and a scrambled hash.
 */
function kvsGetLicenseToken(licenseCode) {
  licenseCode = licenseCode.replace(/\$/g, '');
  const licenseValues = licenseCode.split('').map(c => parseInt(c) || 0);
  const modlicense = licenseCode.replace(/0/g, '1');
  const center = Math.floor(modlicense.length / 2);
  const fronthalf = parseInt(modlicense.substring(0, center + 1));
  const backhalf = parseInt(modlicense.substring(center));
  const modResult = String(4 * Math.abs(fronthalf - backhalf)).substring(0, center + 1);
  const token = [];
  for (let i = 0; i < modResult.length; i++) {
    const current = parseInt(modResult[i]);
    for (let offset = 0; offset < 4; offset++) {
      if (i + offset < licenseValues.length) {
        token.push((licenseValues[i + offset] + current) % 10);
      }
    }
  }
  return token;
}

function kvsGetRealUrl(videoUrl, licenseCode) {
  if (!videoUrl.startsWith('function/0/')) return videoUrl;
  const rawUrl = videoUrl.substring('function/0/'.length);
  try {
    const urlObj = new URL(rawUrl);
    const licenseToken = kvsGetLicenseToken(licenseCode);
    const urlparts = urlObj.pathname.split('/');
    const HASH_LENGTH = 32;
    let hashIndex = -1;
    for (let i = 0; i < urlparts.length; i++) {
      if (urlparts[i].length >= HASH_LENGTH && /^[a-f0-9]+/.test(urlparts[i])) {
        hashIndex = i;
        break;
      }
    }
    if (hashIndex < 0) return rawUrl;
    const hashStr = urlparts[hashIndex].substring(0, HASH_LENGTH);
    const hashRest = urlparts[hashIndex].substring(HASH_LENGTH);
    const indices = Array.from({ length: HASH_LENGTH }, (_, i) => i);
    let accum = 0;
    for (let src = HASH_LENGTH - 1; src >= 0; src--) {
      accum += licenseToken[src];
      let dest = (src + accum) % HASH_LENGTH;
      [indices[src], indices[dest]] = [indices[dest], indices[src]];
    }
    const newHash = indices.map(index => hashStr[index]).join('');
    urlparts[hashIndex] = newHash + hashRest;
    urlObj.pathname = urlparts.join('/');
    return urlObj.toString();
  } catch (e) {
    console.log('[KVS Decode] Error decoding URL:', e.message);
    return rawUrl;
  }
}

/**
 * Check if the URL hostname points to a Pornhub or phncdn domain.
 */
function isBypassTarget(urlStr) {
  try {
    const host = new URL(urlStr).hostname.toLowerCase();
    return host.includes('pornhub') || host.includes('phncdn');
  } catch (e) {
    return false;
  }
}

/**
 * Custom DNS lookup resolver using Cloudflare and Google DNS to bypass ISP DNS hijacking.
 */
function secureDnsLookup(hostname, opts, callback) {
  const resolver = new dns.Resolver();
  resolver.setServers(['1.1.1.1', '8.8.8.8']);
  resolver.resolve4(hostname, (err, addresses) => {
    if (err || addresses.length === 0) {
      return dns.lookup(hostname, opts, callback);
    }
    if (opts.all) {
      callback(null, [{ address: addresses[0], family: 4 }]);
    } else {
      callback(null, addresses[0], 4);
    }
  });
}

/**
 * Fetch HTML content from a URL, supporting optional HTTP proxy routing.
 * Returns { html, headers, statusCode }.
 */
function fetchHtml(targetUrl, headers, proxyUrl = '') {
  return new Promise((resolve, reject) => {
    let parsedTarget;
    try {
      parsedTarget = new URL(targetUrl);
    } catch (e) {
      return reject(new Error(`Invalid target URL: ${targetUrl}`));
    }

    if (proxyUrl) {
      let parsedProxy;
      try {
        parsedProxy = new URL(proxyUrl);
      } catch (e) {
        return reject(new Error(`Invalid proxy URL: ${proxyUrl}`));
      }

      const proxyPort = parsedProxy.port || (parsedProxy.protocol === 'https:' ? 443 : 80);
      const targetPort = parsedTarget.port || (parsedTarget.protocol === 'https:' ? 443 : 80);

      const options = {
        host: parsedProxy.hostname,
        port: proxyPort,
        method: 'CONNECT',
        path: `${parsedTarget.hostname}:${targetPort}`,
        headers: {
          Host: `${parsedTarget.hostname}:${targetPort}`,
        }
      };

      if (parsedProxy.username || parsedProxy.password) {
        const auth = Buffer.from(`${parsedProxy.username}:${parsedProxy.password}`).toString('base64');
        options.headers['Proxy-Authorization'] = `Basic ${auth}`;
      }

      const req = http.request(options);
      req.end();

      req.on('connect', (res, socket) => {
        if (res.statusCode !== 200) {
          socket.destroy();
          return reject(new Error(`Proxy CONNECT failed with status: ${res.statusCode}`));
        }

        const tlsSocket = tls.connect({
          socket: socket,
          servername: parsedTarget.hostname,
          rejectUnauthorized: false
        }, () => {
          const pathAndSearch = (parsedTarget.pathname || '/') + (parsedTarget.search || '');
          let headersStr = `GET ${pathAndSearch} HTTP/1.1\r\n`;
          Object.entries(headers).forEach(([k, v]) => {
            headersStr += `${k}: ${v}\r\n`;
          });
          headersStr += `Host: ${parsedTarget.hostname}\r\nConnection: close\r\n\r\n`;
          tlsSocket.write(headersStr);
        });

        let data = Buffer.alloc(0);
        tlsSocket.on('data', (chunk) => {
          data = Buffer.concat([data, chunk]);
        });

        tlsSocket.on('end', () => {
          const rawResponse = data.toString('utf8');
          const headerEnd = rawResponse.indexOf('\r\n\r\n');
          if (headerEnd === -1) {
            return resolve({ html: rawResponse, headers: {}, statusCode: 200 });
          }

          const headerPart = rawResponse.substring(0, headerEnd);
          const htmlPart = rawResponse.substring(headerEnd + 4);

          const headerLines = headerPart.split('\r\n');
          const statusLine = headerLines[0];
          const statusMatch = statusLine.match(/HTTP\/1\.[01]\s+(\d+)/);
          const statusCode = statusMatch ? parseInt(statusMatch[1], 10) : 200;

          const responseHeaders = {};
          headerLines.slice(1).forEach(line => {
            const parts = line.split(':');
            if (parts.length >= 2) {
              const k = parts[0].trim().toLowerCase();
              const v = parts.slice(1).join(':').trim();
              if (k === 'set-cookie') {
                if (!responseHeaders[k]) responseHeaders[k] = [];
                responseHeaders[k].push(v);
              } else {
                responseHeaders[k] = v;
              }
            }
          });

          resolve({ html: htmlPart, headers: responseHeaders, statusCode });
        });

        tlsSocket.on('error', (err) => {
          reject(err);
        });
      });

      req.on('error', (err) => {
        reject(err);
      });
    } else {
      const requestOptions = {
        headers,
        rejectUnauthorized: false
      };

      if (isBypassTarget(targetUrl)) {
        requestOptions.servername = '';
        requestOptions.lookup = secureDnsLookup;
      }
      
      https.get(targetUrl, requestOptions, (res) => {
        let html = '';
        res.on('data', chunk => html += chunk);
        res.on('end', () => {
          resolve({
            html,
            headers: res.headers,
            statusCode: res.statusCode
          });
        });
      }).on('error', reject);
    }
  });
}

/**
 * Custom extractor for specific sites not supported by yt-dlp
 */
export function customExtractor(url, prevCookies = '') {
  return new Promise(async (resolve, reject) => {
    // Embed Strategy for PornHub: Embed pages are much easier to scrape
    let fetchUrl = url;
    const isPornHub = url.includes('pornhub');
    const isXHamster = url.includes('xhamster');
    const isPimpBunny = url.includes('pimpbunny');

    if (isPornHub) {
      let hostname = 'www.pornhub.com';
      try {
        hostname = new URL(url).hostname;
      } catch (e) {}
      
      const pornhubMatch = url.match(/viewkey=([a-zA-Z0-9]+)/);
      if (pornhubMatch) {
        fetchUrl = `https://${hostname}/view_video.php?viewkey=${pornhubMatch[1]}`;
      } else {
        fetchUrl = url;
      }
    }

    const userAgent = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36';

    let requestCookies = prevCookies;
    if (isPornHub && !requestCookies.includes('platform=')) {
      requestCookies = [requestCookies, 'age_verified=1; accessAgeDisclaimerPH=1; is_adult=1; platform=pc'].filter(Boolean).join('; ');
    }

    const headers = {
      'User-Agent': userAgent,
      'Referer': 'https://www.google.com/',
      'Accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,image/apng,*/*;q=0.8,application/signed-exchange;v=b3;q=0.7',
      'Accept-Language': 'en-US,en;q=0.9',
      'Cache-Control': 'max-age=0',
      'sec-ch-ua': '"Google Chrome";v="131", "Chromium";v="131", "Not_A Brand";v="24"',
      'sec-ch-ua-mobile': '?0',
      'sec-ch-ua-platform': '"Windows"',
      'sec-fetch-dest': 'document',
      'sec-fetch-mode': 'navigate',
      'sec-fetch-site': 'cross-site',
      'sec-fetch-user': '?1',
      'upgrade-insecure-requests': '1',
      'Cookie': requestCookies
    };
    
    try {
      const { html, headers: responseHeaders, statusCode } = await fetchHtml(fetchUrl, headers, PROXY);
      console.log(`[Pornhub Scraper] Fetch URL: ${fetchUrl}, Status: ${statusCode}, HTML length: ${html.length}`);
      
      const newCookies = responseHeaders['set-cookie'] 
        ? (Array.isArray(responseHeaders['set-cookie']) ? responseHeaders['set-cookie'] : [responseHeaders['set-cookie']]).map(c => c.split(';')[0]).join('; ')
        : '';
      const combinedCookies = [prevCookies, newCookies].filter(Boolean).join('; ');
      
      // If we get a redirect, follow it and pass cookies
      if (statusCode >= 300 && statusCode < 400 && responseHeaders.location) {
        let redirectUrl = responseHeaders.location;
        if (!redirectUrl.startsWith('http')) {
          const origin = new URL(url).origin;
          redirectUrl = new URL(redirectUrl, origin).href;
        }
        return customExtractor(redirectUrl, combinedCookies).then(resolve).catch(reject);
      }

      const cookies = combinedCookies;
      const data = html;
      
      if (statusCode >= 400 && !data.includes('mp4')) {
        return reject(new Error(`Site returned error ${statusCode}`));
      }

        // Parse title — try multiple sources (flashvars, og:title, then <title>)
        let title = 'Custom Extracted Video';
        const ogTitleMatch = data.match(/property="og:title"\s+content="([^"]+)"/i) ||
                             data.match(/content="([^"]+)"\s+property="og:title"/i);
        const titleTagMatch = data.match(/<title>([^<]+)<\/title>/i);
        const flashvarsTitleMatch = data.match(/"video_title"\s*:\s*"([^"]+)"/);
        
        if (flashvarsTitleMatch) {
          title = flashvarsTitleMatch[1];
        } else if (ogTitleMatch) {
          title = ogTitleMatch[1];
        } else if (titleTagMatch && !titleTagMatch[1].includes('Embed Player')) {
          title = titleTagMatch[1];
        }
        title = title.replace(' - xHamster', '').replace(' - Pornhub.com', '').replace(' - Pornhub.org', '').trim();

        // Parse duration — try multiple patterns (meta tags, ISO 8601 PT#M#S, JSON integer properties)
        let duration = null;
        let durationLabel = 'Unknown';
        const metaDurationInt = data.match(/<meta\s+property="video:duration"\s+content="(\d+)"/i);
        const durPT = data.match(/PT(\d+H)?(\d+M)?(\d+S)?/i);
        const durInt = data.match(/\"duration\":\s*(\d+)/) ||
                       data.match(/\"video_duration\"\s*:\s*"?(\d+)"?/) ||
                       data.match(/videoDuration\s*:\s*(\d+)/i);

        if (metaDurationInt && metaDurationInt[1]) {
          duration = parseInt(metaDurationInt[1], 10);
        } else if (durPT && (durPT[1] || durPT[2] || durPT[3])) {
          const h = parseInt(durPT[1]) || 0;
          const m = parseInt(durPT[2]) || 0;
          const s = parseInt(durPT[3]) || 0;
          duration = h * 3600 + m * 60 + s;
        } else if (durInt && durInt[1]) {
          duration = parseInt(durInt[1], 10);
        }
        if (duration && duration > 0) {
          durationLabel = formatDuration(duration);
        }

        // Parse thumbnail
        let thumbnail = null;
        const ogImageMatch = data.match(/property="og:image"\s+content="([^"]+)"/i) ||
                             data.match(/content="([^"]+)"\s+property="og:image"/i) ||
                             data.match(/"display_url"\s*:\s*"([^"]+)"/) ||
                             data.match(/"thumbnail_src"\s*:\s*"([^"]+)"/);
        const flashvarsImageMatch = data.match(/"image_url"\s*:\s*"([^"]+)"/);
        
        if (flashvarsImageMatch) {
          thumbnail = flashvarsImageMatch[1].replace(/\\u0026/g, '&').replace(/\\/g, '');
        } else if (ogImageMatch) {
          thumbnail = ogImageMatch[1].replace(/\\u0026/g, '&').replace(/\\/g, '');
        }

        const formats = [];

        // 1. Specific site config extraction (HIGHEST PRIORITY)
        if (isXHamster) {
          const xhMatch = data.match(/\"sources\":\s*(\{[^\}]+\})/);
          if (xhMatch) {
            try {
              const sources = JSON.parse(xhMatch[1]);
              Object.entries(sources).forEach(([label, link]) => {
                if (typeof link === 'string' && link.startsWith('http')) {
                  formats.push({
                    format_id: `custom_direct_url|${link}|${cookies}`,
                    ext: 'mp4',
                    quality: label,
                    resolution: label,
                    filesize_label: 'Unknown',
                    type: 'video+audio'
                  });
                }
              });
            } catch (e) {}
          }
        } else if (isPornHub) {
          // Robust bracket-counting JSON extractor — immune to nested brackets/braces
          function extractJsonValue(html, marker) {
            const idx = html.indexOf(marker);
            if (idx === -1) return null;
            // Find the opening bracket/brace after the marker
            let start = idx + marker.length;
            while (start < html.length && html[start] !== '{' && html[start] !== '[') start++;
            if (start >= html.length) return null;

            const open = html[start];
            const close = open === '{' ? '}' : ']';
            let depth = 0;
            let inString = false;
            let escape = false;
            for (let i = start; i < html.length; i++) {
              const ch = html[i];
              if (escape) { escape = false; continue; }
              if (ch === '\\') { escape = true; continue; }
              if (ch === '"') { inString = !inString; continue; }
              if (inString) continue;
              if (ch === open) depth++;
              else if (ch === close) {
                depth--;
                if (depth === 0) {
                  return html.substring(start, i + 1);
                }
              }
            }
            return null;
          }

          // Helper: fetch JSON from a URL using SNI bypass
          async function fetchJsonUrl(jsonUrl) {
            return new Promise((resolveJson, rejectJson) => {
              const reqOpts = {
                headers: {
                  'User-Agent': 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Mobile/15E148 Safari/604.1',
                  'Referer': url,
                  'Cookie': cookies
                },
                rejectUnauthorized: false
              };
              if (isBypassTarget(jsonUrl)) {
                reqOpts.servername = '';
                reqOpts.lookup = secureDnsLookup;
              }
              https.get(jsonUrl, reqOpts, (jsonRes) => {
                let body = '';
                jsonRes.on('data', chunk => body += chunk);
                jsonRes.on('end', () => {
                  try {
                    resolveJson(JSON.parse(body));
                  } catch (e) {
                    rejectJson(new Error(`JSON parse failed for get_media: ${e.message}`));
                  }
                });
              }).on('error', rejectJson);
            });
          }

          // Helper: process a list of mediaDefinitions into formats
          function addDirectFormats(defs) {
            defs.forEach(def => {
              const link = def.videoUrl || def.url;
              if (!link || typeof link !== 'string' || !link.startsWith('http')) return;
              // Skip HLS streams — we use direct MP4
              if (def.format === 'hls' || link.includes('.m3u8')) return;
              let quality = def.quality || 'HD';
              if (Array.isArray(quality)) {
                quality = quality.length > 0 ? String(quality[0]) : 'Direct MP4';
              }
              // Append resolution label from height if quality is numeric
              const resLabel = def.height ? `${def.height}p` : String(quality);
              // Avoid duplicate URLs or resolutions
              if (formats.some(f => f.format_id.includes(link) || f.resolution === resLabel)) return;
              formats.push({
                format_id: `custom_direct_url|${link}|${cookies}`,
                ext: 'mp4', quality: resLabel, resolution: resLabel, type: 'video+audio'
              });
            });
          }

          // 1. Try flashvars object (contains mediaDefinitions inside)
          const flashvarsJson = extractJsonValue(data, 'flashvars') ||
                                extractJsonValue(data, 'flashvars_');
          let allDefs = [];
          if (flashvarsJson) {
            try {
              const vars = JSON.parse(flashvarsJson.replace(/\\\//g, '/'));
              allDefs = vars.mediaDefinitions || [];
            } catch (e) {
              console.log('[Pornhub Scraper] flashvars JSON parse failed:', e.message);
            }
          }

          // 2. Fallback: Try mediaDefinitions array directly
          if (allDefs.length === 0) {
            const mediaDefsJson = extractJsonValue(data, '"mediaDefinitions"');
            if (mediaDefsJson) {
              try {
                allDefs = JSON.parse(mediaDefsJson.replace(/\\\//g, '/'));
              } catch (e) {
                console.log('[Pornhub Scraper] mediaDefinitions JSON parse failed:', e.message);
              }
            }
          }

          if (allDefs.length > 0) {
            // Separate remote (get_media redirect) entries from direct entries
            const remoteDefs = allDefs.filter(d => d.remote === true);
            const directDefs = allDefs.filter(d => !d.remote);

            // Add any direct (non-remote, non-HLS) entries first
            addDirectFormats(directDefs);

            // Follow remote get_media URLs to resolve actual CDN links
            for (const remoteDef of remoteDefs) {
              const mediaUrl = remoteDef.videoUrl || remoteDef.url;
              if (!mediaUrl || !mediaUrl.startsWith('http')) continue;
              try {
                console.log(`[Pornhub Scraper] Following get_media URL...`);
                const resolvedDefs = await fetchJsonUrl(mediaUrl);
                if (Array.isArray(resolvedDefs)) {
                  addDirectFormats(resolvedDefs);
                }
              } catch (e) {
                console.log('[Pornhub Scraper] get_media fetch failed:', e.message);
              }
            }

            console.log(`[Pornhub Scraper] Total formats extracted: ${formats.length}`);
          }

          // 3. Mobile-specific pattern: video_url or link_mp4 (very reliable on m.pornhub.com)
          const mobileMatch = data.match(/\"video_url\":\"([^\"]+)\"/) || data.match(/link_mp4\":\"([^\"]+)\"/);
          if (mobileMatch) {
            const link = mobileMatch[1].replace(/\\\//g, '/');
            if (!formats.some(f => f.format_id.includes(link))) {
              formats.push({
                format_id: `custom_direct_url|${link}|${cookies}`,
                ext: 'mp4', quality: 'Mobile SD', resolution: 'Mobile SD', type: 'video+audio'
              });
            }
          }

          // 4. Fallback: search for direct .mp4 URLs anywhere in script tags
          if (formats.length === 0) {
            const mp4Matches = data.match(/https?:\/\/[^\s"'<>]+?\.mp4(?:(?!&quot;|&#0*34;|&#0*39;|&#x27;)[^\s"'<>\]\}])*/gi) || [];
            mp4Matches.forEach(link => {
              if (link.includes('video') && !link.includes('preview')) {
                const finalLink = link.replace(/\\\//g, '/').replace(/&amp;/g, '&');
                formats.push({
                  format_id: `custom_direct_url|${finalLink}|${cookies}`,
                  ext: 'mp4', quality: 'HD', resolution: 'HD', type: 'video+audio'
                });
              }
            });
          }
        } else if (isPimpBunny) {
          const seenUrls = new Set();
          const addPimpBunnyFormat = (rawUrl, labelHint) => {
            if (!rawUrl || typeof rawUrl !== 'string') return;
            let link = rawUrl.replace(/\\\//g, '/').replace(/\\/g, '').replace(/&amp;/g, '&').trim();
            if (link.startsWith('function/0/')) {
              link = licenseCode ? kvsGetRealUrl(link, licenseCode) : link.replace('function/0/', '');
            } else {
              link = link.replace(/^function\/\d+\/(https?:\/\/)/i, '$1');
            }
            if (link.startsWith('//')) link = `https:${link}`;
            if (!/^https?:\/\//i.test(link) || link.includes('upgrade=true') || seenUrls.has(link)) return;
            seenUrls.add(link);

            let resLabel = labelHint || 'HD';
            const fnameRes = link.match(/(\d{3,4})p\.mp4/i);
            if (fnameRes && (!labelHint || resLabel === 'SD' || resLabel === 'HD')) {
              resLabel = fnameRes[1] + 'p';
            }
            formats.push({
              format_id: `custom_direct_url|${link}|${cookies}`,
              ext: 'mp4',
              quality: resLabel,
              resolution: resLabel,
              filesize_label: 'Unknown',
              type: 'video+audio'
            });
          };

          // Extract license_code for KVS hash decoding
          const licenseMatch = data.match(/license_code:\s*'([^']+)'/);
          const licenseCode = licenseMatch ? licenseMatch[1] : '';
          if (licenseCode) {
            console.log(`[KVS] Found license_code: ${licenseCode}`);
          }

          // 1. Prefer structured Astro island props (sources array)
          const astroProps = extractAstroProps(data);
          if (Array.isArray(astroProps.sources)) {
            astroProps.sources.forEach(srcItem => {
              if (srcItem && typeof srcItem === 'object' && srcItem.src) {
                addPimpBunnyFormat(srcItem.src, srcItem.name || srcItem.quality || 'HD');
              }
            });
          }

          // 2. Classic KVS player config keys
          const configPatterns = [
            { key: 'video_url', label: '360p' },
            { key: 'video_alt_url', label: 'SD' },
            { key: 'video_alt_url2', label: '720p' },
            { key: 'video_alt_url3', label: '1080p' },
            { key: 'video_alt_url4', label: '2K' },
            { key: 'video_alt_url5', label: '4K' }
          ];

          configPatterns.forEach(p => {
            const urlMatch = data.match(new RegExp(`${p.key}:\\s*'([^']+)'`));
            if (urlMatch) {
              addPimpBunnyFormat(urlMatch[1], p.label);
            }
          });

          // 3. JSON-LD VideoObject contentUrl fallback
          if (formats.length === 0) {
            const ldRegex = /<script[^>]+type=["']application\/ld\+json["'][^>]*>([\s\S]*?)<\/script>/gi;
            let ldMatch;
            while ((ldMatch = ldRegex.exec(data)) !== null) {
              try {
                const parsed = JSON.parse(ldMatch[1].trim());
                const items = Array.isArray(parsed) ? parsed : [parsed];
                for (const item of items) {
                  if (item && item['@type'] === 'VideoObject' && item.contentUrl) {
                    addPimpBunnyFormat(item.contentUrl, 'HD');
                  }
                }
              } catch {
                // Ignore invalid JSON-LD blocks
              }
            }
          }
        }

        // 2. Fallback Generic Scraping (LOWER PRIORITY)
        if (formats.length === 0) {
          const mp4Matches = data.match(/https?:\/\/[^\s"'<>]+?\.mp4(?:(?!&quot;|&#0*34;|&#0*39;|&#x27;)[^\s"'<>\]\}])*/gi) || [];
          // Extract license_code for KVS decode if not already done
          let fallbackLicense = '';
          if (isPimpBunny) {
            const flm = data.match(/license_code:\s*'([^']+)'/);
            fallbackLicense = flm ? flm[1] : '';
          }
          const uniqueMp4s = [...new Set(mp4Matches.map(m => {
            let link = m.replace(/\\\//g, '/').replace(/\\/g, '').replace(/&amp;/g, '&');
            if (isPimpBunny && link.includes('function/0/')) {
              link = fallbackLicense ? kvsGetRealUrl(link, fallbackLicense) : link.replace('function/0/', '');
            }
            return link;
          }))]
            .filter(link => !link.includes('_preview.mp4') && !link.toLowerCase().endsWith('.jpg'));

          uniqueMp4s.forEach(link => {
            // Only add if this link is not already present in formats
            if (!formats.some(f => f.format_id.includes(link))) {
              let resLabel = 'HD';
              if (link.includes('_2160p') || link.includes('2160p')) resLabel = '4K';
              else if (link.includes('_1440p') || link.includes('1440p')) resLabel = '2K';
              else if (link.includes('_1080p') || link.includes('1080p')) resLabel = '1080p';
              else if (link.includes('_720p') || link.includes('720p')) resLabel = '720p';
              else if (link.includes('_480p') || link.includes('480p')) resLabel = '480p';
              else if (link.includes('_360p') || link.includes('360p')) resLabel = '360p';

              formats.push({
                format_id: `custom_direct_url|${link}|${cookies}`,
                ext: 'mp4',
                quality: resLabel,
                resolution: resLabel,
                filesize_label: 'Unknown',
                type: 'video+audio'
              });
            }
          });
        }

        if (formats.length > 0) {
          const qualityMap = { '4K': 2160, '2160p': 2160, '2K': 1440, '1440p': 1440, '1080p': 1080, '720p': 720, 'HD': 719, '480p': 480, '360p': 360, 'SD': 359 };
          formats.sort((a, b) => (qualityMap[b.resolution] || 0) - (qualityMap[a.resolution] || 0));

          // Refine title for PornHub
          let uploader = isXHamster ? 'xHamster' : 'Web';
          if (isPornHub) {
            uploader = 'PornHub';
            title = title.replace(' - Pornhub.com', '').replace(' - Pornhub.org', '').trim();
          }

          resolve({
            title,
            thumbnail,
            duration,
            duration_label: durationLabel,
            uploader: uploader,
            view_count: null,
            upload_date: null,
            webpage_url: url,
            extractor: 'custom-scraper',
            formats: formats
          });
        } else {
          reject(new Error('Could not find any direct video links in page source.'));
        }
      } catch (err) {
        reject(err);
      }
    });
}

/**
 * Fast YouTube oEmbed metadata fallback for cloud environments like Render
 */
async function getYtOembedFallback(url) {
  const oembedUrl = `https://www.youtube.com/oembed?url=${encodeURIComponent(url)}&format=json`;
  const res = await fetch(oembedUrl);
  if (!res.ok) throw new Error('YouTube video not found or private.');
  const data = await res.json();
  
  const videoIdMatch = url.match(/(?:v=|\/|embed\/|shorts\/)([a-zA-Z0-9_-]{11})/);
  const videoId = videoIdMatch ? videoIdMatch[1] : '';

  let duration = 0;
  if (videoId) {
    try {
      const pageRes = await fetch(`https://www.youtube.com/watch?v=${videoId}`, {
        headers: { 'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36' }
      });
      const pageHtml = await pageRes.text();
      const match = pageHtml.match(/"lengthSeconds":"(\d+)"/);
      if (match && match[1]) {
        duration = parseInt(match[1], 10);
      }
    } catch (e) {}
  }

  return {
    id: videoId,
    title: data.title || 'YouTube Video',
    thumbnail: data.thumbnail_url || (videoId ? `https://i.ytimg.com/vi/${videoId}/hqdefault.jpg` : ''),
    uploader: data.author_name || 'YouTube Channel',
    duration: duration,
    extractor: 'youtube',
    is_fake_fallback: true,
    formats: [
      { format_id: 'best', resolution: '1080p Full HD', height: 1080, ext: 'mp4', type: 'video', filesize: null },
      { format_id: '720p', resolution: '720p HD', height: 720, ext: 'mp4', type: 'video', filesize: null },
      { format_id: '480p', resolution: '480p SD', height: 480, ext: 'mp4', type: 'video', filesize: null },
      { format_id: '360p', resolution: '360p SD', height: 360, ext: 'mp4', type: 'video', filesize: null },
      { format_id: 'audio_only', resolution: 'MP3 Audio (High Quality)', ext: 'mp3', type: 'audio', filesize: null },
    ]
  };
}

