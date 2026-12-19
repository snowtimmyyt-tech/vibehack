Unicode true
!include "MUI2.nsh"
!macro VERSION V DIR
  SetOutPath "${DIR}\mods"
  Delete "${DIR}\mods\vibehack-*.jar"
  File "payload\mods-${V}\*.jar"
  SetOutPath "$APPDATA\.minecraft\versions\fabric-loader-0.17.3-${V}"
  File "payload\fabric-loader-0.17.3-${V}.json"
!macroend
!define UNKEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\VIBEHACK"
Name "VIBEHACK"
OutFile "VIBEHACK-Setup.exe"
RequestExecutionLevel user
InstallDir "$APPDATA\.vibehack"

!define MUI_WELCOMEPAGE_TEXT "This adds VIBEHACK (Minecraft 1.21.1) to your Minecraft Launcher.$\r$\n$\r$\nClose the Minecraft Launcher before continuing."
!define MUI_FINISHPAGE_TEXT "Done. Open VIBEHACK from your desktop and press Play."
!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "English"

Section
  IfFileExists "$APPDATA\.minecraft\launcher_profiles.json" found
    MessageBox MB_ICONSTOP "Minecraft Launcher data wasn't found. Install Minecraft Java Edition, open the launcher once, then run this again." /SD IDOK
    Abort
  found:
  SetOutPath "$INSTDIR"
  File "payload\vibehack-launcher.exe"
  File "payload\LICENSE"
  File "payload\THIRD_PARTY_NOTICES.md"
  File "payload\BARITONE-LICENSE"
  CreateShortcut "$DESKTOP\VIBEHACK.lnk" "$INSTDIR\vibehack-launcher.exe"
  CreateShortcut "$SMPROGRAMS\VIBEHACK.lnk" "$INSTDIR\vibehack-launcher.exe"
  !insertmacro VERSION "1.21.1" "$INSTDIR"
  SetOutPath "$INSTDIR\schematics"
  File "payload\schematics\*.schematic"
  InitPluginsDir
  File "/oname=$PLUGINSDIR\add-profile.ps1" "add-profile.ps1"
  nsExec::ExecToLog 'powershell -NoProfile -ExecutionPolicy Bypass -File "$PLUGINSDIR\add-profile.ps1" -McDir "$APPDATA\.minecraft" -Root "$INSTDIR"'
  Pop $0
  StrCmp $0 "0" ok
    MessageBox MB_ICONSTOP "Couldn't add VIBEHACK to the Minecraft Launcher (error $0)." /SD IDOK
    Abort
  ok:
  WriteUninstaller "$INSTDIR\Uninstall.exe"
  WriteRegStr HKCU "${UNKEY}" "DisplayName" "VIBEHACK"
  WriteRegStr HKCU "${UNKEY}" "Publisher" "VIBE DEVELOPER"
  WriteRegStr HKCU "${UNKEY}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
SectionEnd

Section "Uninstall"
  ; Leaves worlds, screenshots and settings in place.
  Delete "$INSTDIR\mods\vibehack-*.jar"
  Delete "$INSTDIR\mods\meteor-client.jar"
  Delete "$INSTDIR\mods\baritone-api-fabric-*.jar"
  Delete "$INSTDIR\schematics\skullgate-spire-citadel.schematic"
  Delete "$INSTDIR\LICENSE"
  Delete "$INSTDIR\THIRD_PARTY_NOTICES.md"
  Delete "$INSTDIR\BARITONE-LICENSE"
  Delete "$INSTDIR\Uninstall.exe"
  Delete "$INSTDIR\vibehack-launcher.exe"
  Delete "$DESKTOP\VIBEHACK.lnk"
  Delete "$SMPROGRAMS\VIBEHACK.lnk"
  DeleteRegKey HKCU "${UNKEY}"
SectionEnd
