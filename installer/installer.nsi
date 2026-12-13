Unicode true
!include "MUI2.nsh"
!include "x64.nsh"

!define APPNAME "文凡云 WenFanCloud"
!define APPEXE "WenFanCloud.exe"
!define APPVERSION "1.3.0"
!define PUBLISHER "MCWenFan"

Name "${APPNAME}"
OutFile "${__FILEDIR__}\..\release\WenFanCloud-Setup-1.3.0.exe"
InstallDir "$PROGRAMFILES64\WenFanCloud"
InstallDirRegKey HKLM "Software\WenFanCloud" "InstallDir"
RequestExecutionLevel admin
SetCompressor /SOLID lzma
ShowInstDetails show
ShowUninstDetails show

!define MUI_ICON "${__FILEDIR__}\..\build\app.ico"
!define MUI_UNICON "${__FILEDIR__}\..\build\app.ico"
!define MUI_ABORTWARNING

!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!define MUI_FINISHPAGE_RUN "$INSTDIR\${APPEXE}"
!define MUI_FINISHPAGE_RUN_TEXT "立即启动文凡云（托盘菜单可开启/关闭开机自启）"
!insertmacro MUI_PAGE_FINISH

!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "SimpChinese"

Section "Install"
  SetOutPath "$INSTDIR"
  File /r "${__FILEDIR__}\..\build\appimage\WenFanCloud\*.*"
  WriteUninstaller "$INSTDIR\Uninstall.exe"

  SetOutPath "$INSTDIR"
  File "${__FILEDIR__}\..\release\WenFanCloud-android.apk"
  File "${__FILEDIR__}\安装安卓.bat"
  SetOutPath "$INSTDIR\adb"
  File "${__FILEDIR__}\..\build\android-adb\platform-tools\adb.exe"
  File "${__FILEDIR__}\..\build\android-adb\platform-tools\AdbWinApi.dll"
  File "${__FILEDIR__}\..\build\android-adb\platform-tools\AdbWinUsbApi.dll"
  SetOutPath "$INSTDIR"
  CreateShortCut "$SMPROGRAMS\文凡云\一键安装安卓版.lnk" "$INSTDIR\安装安卓.bat" "" "$INSTDIR\安装安卓.bat" 0
  CreateDirectory "$SMPROGRAMS\文凡云"
  CreateShortCut "$SMPROGRAMS\文凡云\文凡云.lnk" "$INSTDIR\${APPEXE}" "" "$INSTDIR\${APPEXE}" 0
  CreateShortCut "$SMPROGRAMS\文凡云\卸载文凡云.lnk" "$INSTDIR\Uninstall.exe"
  CreateShortCut "$DESKTOP\文凡云.lnk" "$INSTDIR\${APPEXE}" "" "$INSTDIR\${APPEXE}" 0

  WriteRegStr HKLM "Software\WenFanCloud" "InstallDir" "$INSTDIR"
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\WenFanCloud" "DisplayName" "${APPNAME}"
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\WenFanCloud" "DisplayVersion" "${APPVERSION}"
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\WenFanCloud" "Publisher" "${PUBLISHER}"
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\WenFanCloud" "DisplayIcon" "$INSTDIR\${APPEXE}"
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\WenFanCloud" "InstallLocation" "$INSTDIR"
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\WenFanCloud" "UninstallString" '"$INSTDIR\Uninstall.exe"'
  WriteRegDWORD HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\WenFanCloud" "NoModify" 1
  WriteRegDWORD HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\WenFanCloud" "NoRepair" 1

  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Run" "WenFanCloud" '"$INSTDIR\${APPEXE}" --tray'

  DetailPrint "配置防火墙规则（局域网访问 47880-47899 / 8787 / 47823）"
  nsExec::Exec 'netsh advfirewall firewall delete rule name="WenFanCloud"'
  nsExec::Exec 'netsh advfirewall firewall delete rule name="WenFanCloud-UDP"'
  nsExec::Exec 'netsh advfirewall firewall add rule name="WenFanCloud" dir=in action=allow protocol=TCP localport=47880-47899,8787'
  nsExec::Exec 'netsh advfirewall firewall add rule name="WenFanCloud-UDP" dir=in action=allow protocol=UDP localport=47823'
SectionEnd

Section "Uninstall"
  nsExec::Exec 'taskkill /f /im ${APPEXE}'
  Sleep 800
  Delete "$DESKTOP\文凡云.lnk"
  Delete "$SMPROGRAMS\文凡云\文凡云.lnk"
  Delete "$SMPROGRAMS\文凡云\卸载文凡云.lnk"
  Delete "$SMPROGRAMS\文凡云\一键安装安卓版.lnk"
  RMDir "$SMPROGRAMS\文凡云"
  DeleteRegValue HKCU "Software\Microsoft\Windows\CurrentVersion\Run" "WenFanCloud"
  nsExec::Exec 'netsh advfirewall firewall delete rule name="WenFanCloud"'
  nsExec::Exec 'netsh advfirewall firewall delete rule name="WenFanCloud-UDP"'
  DeleteRegKey HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\WenFanCloud"
  DeleteRegKey HKLM "Software\WenFanCloud"
  RMDir /r "$INSTDIR"
SectionEnd
