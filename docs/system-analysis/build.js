// 把 report.html 輸出成 PDF / Prints report.html to a PDF with page numbers.
// 用法 / Usage: node build.js
// 圖檔先用 PlantUML 產生 / Render diagrams first: java -jar plantuml.jar -tsvg diagrams/*.puml
// 需要 Graphviz 與 Noto Sans CJK TC 字型 / Needs Graphviz and the Noto Sans CJK TC font.
const { chromium } = require('playwright');
const path = require('path');

(async () => {
  const browser = await chromium.launch();
  const page = await browser.newPage();
  await page.goto('file://' + path.join(__dirname, 'report.html'), { waitUntil: 'networkidle' });
  await page.pdf({
    path: path.join(__dirname, '運動地圖_系統分析與套件設計.pdf'),
    format: 'A4',
    preferCSSPageSize: true,
    printBackground: true,
    displayHeaderFooter: true,
    headerTemplate: '<span></span>',
    // 頁尾：報告名稱與頁碼 / Footer: report name and page number
    footerTemplate:
      '<div style="width:100%;font-family:\'Noto Sans CJK TC\';font-size:8.5pt;color:#5E6658;' +
      'text-align:right;padding-right:17mm;">運動地圖｜系統分析　<span class="pageNumber"></span></div>',
  });
  await browser.close();
})();
