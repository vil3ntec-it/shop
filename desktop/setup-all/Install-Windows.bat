@echo off
chcp 65001 >nul
rem «KARMOD3» — نصب روی ویندوز (۶۴ بیت)
if /I not "%PROCESSOR_ARCHITECTURE%"=="AMD64" if /I not "%PROCESSOR_ARCHITEW6432%"=="AMD64" if /I not "%PROCESSOR_ARCHITECTURE%"=="ARM64" (
  echo این ویندوز ۳۲ بیتی است و برنامهٔ «KARMOD3» ۶۴ بیتی است.
  echo برنامهٔ اندروید (گوشی یا تبلت) با همان حساب: https://vil3ntec-it.github.io/shop/download.html
  pause
  exit /b 1
)
start "" "%~dp0Windows\MyShop-Windows-Setup.exe"
