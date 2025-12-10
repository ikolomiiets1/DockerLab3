//Завантаження станцій та поїздів
fetch('/api/stations')
    .then(r => r.json())
    .then(stations => {
        const grid = document.getElementById('stationGrid');
        grid.innerHTML = '';
        stations.forEach(station => {
            const card = document.createElement('div');
            card.className = 'station-card';
            card.innerHTML = `
                <div class="station-name">${station.name}</div>
            `;

            //TODO

            grid.appendChild(card);
        })
    })
    .catch(e => {
        document.getElementById('stationGrid').innerHTML = '<p style="color:red">Помилка підключення: ' + e.message + '</p>';
    })