const { app, BrowserWindow, session } = require('electron');
const path = require('node:path');

function createWindow() {
  const appAssets = app.isPackaged
    ? path.join(process.resourcesPath, 'app-assets')
    : path.resolve(__dirname, '../app/src/main/assets');

  const win = new BrowserWindow({
    title: 'STALKER: Камчатка — ПДА',
    width: 1440,
    height: 940,
    minWidth: 900,
    minHeight: 650,
    backgroundColor: '#10160f',
    autoHideMenuBar: true,
    webPreferences: { contextIsolation: true, nodeIntegration: false, sandbox: true }
  });
  win.webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
  win.loadFile(path.join(appAssets, 'index.html'));
}

app.whenReady().then(() => {
  session.defaultSession.setPermissionRequestHandler((_contents, permission, callback) => callback(permission === 'geolocation'));
  session.defaultSession.setPermissionCheckHandler((_contents, permission) => permission === 'geolocation');
  createWindow();
  app.on('activate', () => { if (BrowserWindow.getAllWindows().length === 0) createWindow(); });
});
app.on('window-all-closed', () => { if (process.platform !== 'darwin') app.quit(); });
