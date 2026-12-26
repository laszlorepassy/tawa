; The installer of the Windows app: for one user, without administrator rights.
Unicode true
!include MUI2.nsh
!include FileFunc.nsh

!define UNINSTALL_KEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\Tawa"

Name "Tawa"
OutFile "${OUTPUT}"
RequestExecutionLevel user
InstallDir "$LOCALAPPDATA\Programs\Tawa"
InstallDirRegKey HKCU "${UNINSTALL_KEY}" "InstallLocation"
SetCompressor /SOLID lzma
ManifestDPIAware true

!define MUI_ICON "${FILES}/tawa.ico"
!define MUI_UNICON "${FILES}/tawa.ico"
!define MUI_ABORTWARNING
!define MUI_FINISHPAGE_RUN "$INSTDIR\Tawa.exe"
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "English"
!insertmacro MUI_LANGUAGE "Hungarian"

LangString NOT_EMPTY ${LANG_ENGLISH} "This folder has other files in it. Choose an empty one, or the one Tawa is in."
LangString NOT_EMPTY ${LANG_HUNGARIAN} "Ebben a mappában más fájlok vannak. Válassz üreset, vagy azt, amelyikben a Tawa van."
LangString IN_USE ${LANG_ENGLISH} "Tawa is still running. Close it with Quit on its icon next to the clock, then try again."
LangString IN_USE ${LANG_HUNGARIAN} "A Tawa még fut. Zárd be az óra melletti ikonjának Kilépés menüpontjával, aztán próbáld újra."
LangString DELETE_DATA ${LANG_ENGLISH} "Delete your practices and records too? This cannot be undone. Choose No to keep them for a later installation."
LangString DELETE_DATA ${LANG_HUNGARIAN} "Töröljem a gyakorlásaidat és a bejegyzéseidet is? Ezt nem lehet visszavonni. A Nem választásával megmaradnak egy későbbi telepítéshez."

; The app starts this installer with /S /RESTART=window or /RESTART=tray to update itself: see WindowsInstaller.kt.
!macro RestartIfAsked
  ${GetParameters} $2
  ClearErrors
  ${GetOptions} $2 "/RESTART=" $3
  ${IfNot} ${Errors}
    ${If} $3 == "tray"
      Exec '"$INSTDIR\Tawa.exe" --tray'
    ${Else}
      Exec '"$INSTDIR\Tawa.exe"'
    ${EndIf}
  ${EndIf}
!macroend

!macro CloseRunning
  ; The app closes itself, after putting a running sitting away.
  ${If} ${FileExists} "$INSTDIR\Tawa.exe"
    ExecWait '"$INSTDIR\Tawa.exe" --quit'
  ${EndIf}
  ; Windows does not let a running exe be opened for writing. It may need a moment to end.
  ${If} ${FileExists} "$INSTDIR\Tawa.exe"
    StrCpy $1 0
    ${Do}
      ClearErrors
      FileOpen $0 "$INSTDIR\Tawa.exe" a
      ${IfNot} ${Errors}
        FileClose $0
        ${ExitDo}
      ${EndIf}
      ${If} $1 == 10
        MessageBox MB_OK|MB_ICONEXCLAMATION "$(IN_USE)" /SD IDOK
        !insertmacro RestartIfAsked
        Abort
      ${EndIf}
      IntOp $1 $1 + 1
      Sleep 500
    ${Loop}
  ${EndIf}
!macroend

; The uninstaller deletes the folder, so it must be the app's own.
Function .onVerifyInstDir
  ${If} ${FileExists} "$INSTDIR\*.*"
  ${AndIfNot} ${FileExists} "$INSTDIR\Tawa.exe"
    ${DirState} "$INSTDIR" $0
    ${If} $0 == 1
      Abort
    ${EndIf}
  ${EndIf}
FunctionEnd

Section
  ${If} ${FileExists} "$INSTDIR\*.*"
  ${AndIfNot} ${FileExists} "$INSTDIR\Tawa.exe"
    ${DirState} "$INSTDIR" $0
    ${If} $0 == 1
      MessageBox MB_OK|MB_ICONEXCLAMATION "$(NOT_EMPTY)" /SD IDOK
      Abort
    ${EndIf}
  ${EndIf}
  !insertmacro CloseRunning
  ; The jars have their versions in their names, so the old ones would stay. The user's data is in another folder.
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"
  SetOutPath "$INSTDIR"
  File /r "${FILES}/*.*"
  WriteUninstaller "$INSTDIR\uninstall.exe"
  CreateShortcut "$SMPROGRAMS\Tawa.lnk" "$INSTDIR\Tawa.exe"
  CreateShortcut "$DESKTOP\Tawa.lnk" "$INSTDIR\Tawa.exe"
  WriteRegStr HKCU "${UNINSTALL_KEY}" "DisplayName" "Tawa"
  WriteRegStr HKCU "${UNINSTALL_KEY}" "DisplayVersion" "${VERSION}"
  WriteRegStr HKCU "${UNINSTALL_KEY}" "DisplayIcon" "$INSTDIR\Tawa.exe"
  WriteRegStr HKCU "${UNINSTALL_KEY}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKCU "${UNINSTALL_KEY}" "UninstallString" '"$INSTDIR\uninstall.exe"'
  WriteRegStr HKCU "${UNINSTALL_KEY}" "QuietUninstallString" '"$INSTDIR\uninstall.exe" /S'
  WriteRegDWORD HKCU "${UNINSTALL_KEY}" "EstimatedSize" ${SIZE}
  WriteRegDWORD HKCU "${UNINSTALL_KEY}" "NoModify" 1
  WriteRegDWORD HKCU "${UNINSTALL_KEY}" "NoRepair" 1
  !insertmacro RestartIfAsked
SectionEnd

Section "Uninstall"
  !insertmacro CloseRunning
  ; Written by the app itself: see Autostart.kt.
  DeleteRegValue HKCU "Software\Microsoft\Windows\CurrentVersion\Run" "Tawa"
  Delete "$SMPROGRAMS\Tawa.lnk"
  Delete "$DESKTOP\Tawa.lnk"
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"
  Delete "$INSTDIR\Tawa.exe"
  Delete "$INSTDIR\tawa.ico"
  Delete "$INSTDIR\NOTICE.txt"
  Delete "$INSTDIR\LICENSE.txt"
  Delete "$INSTDIR\THIRD_PARTY_NOTICES.txt"
  Delete "$INSTDIR\uninstall.exe"
  RMDir "$INSTDIR"
  DeleteRegKey HKCU "${UNINSTALL_KEY}"
  ; See DataFolder.kt. Without a window, as in a silent uninstall, the data stays.
  MessageBox MB_YESNO|MB_ICONQUESTION|MB_DEFBUTTON2 "$(DELETE_DATA)" /SD IDNO IDNO keep
    RMDir /r "$LOCALAPPDATA\Tawa"
  keep:
SectionEnd
