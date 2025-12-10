//Обробка форми SQL запитів
document.getElementById('sqlForm').addEventListener('submit', async (e) => {
    e.preventDefault();

    const sqlInput = document.getElementById('sqlInput');
    const sqlQuery = sqlInput.value.trim();
    const resultSection = document.getElementById('resultSection');
    const resultContent = document.getElementById('resultContent');

    if (!sqlQuery) {
        alert("Будь ласка, введіть SQL-запит");
        return;
    }

    //Показуємо індикатор завантаження
    resultSection.style.display = 'block';
    resultContent.innerHTML = '<div class="loading">Виконання запиту...</div>';

    try {
        const formData = new FormData();
        formData.append('sql', sqlQuery);

        const response = await fetch('/api/execute-safe-sql', {
            method: 'POST',
            body: formData
        });

        const data = await response.json();

        if (data.success) {
            if (data.type === 'read' || data.type === 'SELECT' || data.type === 'OTHER') {
                //Відображення результатів у вигляді таблиці
                let html = '<div class="success-message">Запит виконано успішно!</div>'
                html += '<div class="table-container"><table class="result-table"><thead><tr>';

                //Заголовки колонок
                data.columns.forEach(col => {
                    html += `<th>${escapeHtml(col)}</th>`
                });
                html += '</tr></thead><tbody>';

                //Рядки даних
                if (data.rows && data.rows.length > 0) {
                    data.rows.forEach(row => {
                        html += '<tr>';
                        row.forEach(cell => {
                            const cellValue = cell === null ? '<em>NULL</em>' : escapeHtml(String(cell));
                            html += `<td>${cellValue}</td>`;
                        });
                        html += '</tr>';
                    });
                } else {
                    html += `<tr><td colspan="${data.columns.length}">Немає даних</td></tr>`;
                }

                html += '</tbody></table></div>';
                html += `<div class="row-count">Знайдено рядків: ${data.rows ? data.rows.length : 0}</div>`;

                resultContent.innerHTML = html;
            } else {
                //INSERT, UPDATE, DELETE
                const operationName = {
                    'insert': 'Вставка',
                    'update': 'Оновлення',
                    'delete': 'Видалення',
                    'INSERT': 'Вставка',
                    'UPDATE': 'Оновлення',
                    'DELETE': 'Видалення'
                }[data.type] || data.type;

                resultContent.innerHTML = `
                    <div class="success-message"> ${operationName} виконано успішно!</div>
                    <div class="affected-rows">Змінено рядків: ${data.affectedRows}</div>
                `;
            }
        } else {
            resultContent.innerHTML = `
                    <div class="error-message">Помилка виконання запиту: </div>
                     <div class="error-details">${escapeHtml(data.error || data.message || 'Невідома помилка')}</div>
                `;
        }
    }
    catch
        (error) {
        resultContent.innerHTML = `
            <div class="error-message">Помилка!</div>
            <div class="error-details">${escapeHtml(error.message)}</div>
        `;
    }
})

//Функція для екранування HTML
function escapeHtml(text) {
    const div = document.createElement('div');
    div.textContent = text;
    return div.innerHTML;
}