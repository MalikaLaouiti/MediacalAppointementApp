/* =====================================================================
   MediRDV - interface web (JavaScript simple, sans framework)
   Appels relatifs : proxifiés par Vite vers la Gateway (http://localhost:8888)
   ===================================================================== */

// ---------- Variables globales ----------
const ic = n => `<svg class="ic"><use href="#i-${n}"/></svg>`;
let token = null;          // le JWT
let user = null;           // { username, fullName, role }
let currentView = null;
let toastedCount = null;   // notifications deja annoncees par une alerte
let seenCount = null;      // notifications deja vues sur la page Notifications
let stash = [];            // objets gardes en memoire pour les boutons (evite les soucis d'apostrophes)
let notificationTimer = null;
const AVATAR_COLORS = ['#52796F', '#84A98C', '#354F52', '#4385B8', '#78857D', '#D97706'];

// ---------- Petits outils ----------

// Echappe le texte pour eviter d'injecter du HTML
function esc(text) {
    return String(text ?? '').replace(/[&<>"']/g, c =>
        ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}

function $(id) {
    return document.getElementById(id);
}

// Garde un objet en memoire et renvoie son numero (utilise dans les onclick)
function keep(obj) {
    stash.push(obj);
    return stash.length - 1;
}

function formatDay(iso) {
    return new Date(iso).toLocaleDateString('fr-FR', { weekday: 'long', day: '2-digit', month: 'long' });
}

function formatTime(iso) {
    return new Date(iso).toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
}

function formatFull(iso) {
    return formatDay(iso) + ' à ' + formatTime(iso);
}

function toast(message, type) {
    const div = document.createElement('div');
    div.className = 'toast ' + (type || '');
    div.textContent = message;
    $('toasts').appendChild(div);
    setTimeout(() => div.remove(), 4500);
}

// Fenetre de confirmation : renvoie une promesse (true = confirme)
function confirmModal(title, message) {
    return new Promise(resolve => {
        $('modal-title').textContent = title;
        $('modal-text').innerHTML = message;
        $('modal').hidden = false;
        const close = result => {
            $('modal').hidden = true;
            resolve(result);
        };
        $('modal-ok').onclick = () => close(true);
        $('modal-cancel').onclick = () => close(false);
    });
}

// ---------- Appels a l'API (via la Gateway) ----------
async function api(path, options = {}) {
    const headers = { 'Content-Type': 'application/json' };
    if (token) {
        headers['Authorization'] = 'Bearer ' + token;
    }
    let response;
    try {
        response = await fetch(path, { ...options, headers });
    } catch (e) {
        throw new Error("Impossible de joindre le serveur. Les services sont-ils démarrés ?");
    }

    const text = await response.text();
    let data = null;
    try {
        data = text ? JSON.parse(text) : null;
    } catch (e) {
        data = null;
    }

    if (!response.ok) {
        if (response.status === 401 && token) {
            logout('Session expirée, reconnectez-vous.');
        }
        const messages = {
            400: 'Données invalides',
            403: 'Accès refusé',
            404: 'Introuvable',
            409: 'Conflit : cette action est impossible (déjà réservé ou déjà existant)',
            503: 'Un service est indisponible, réessayez dans un instant'
        };
        const error = new Error((data && data.message) || messages[response.status] || 'Erreur ' + response.status);
        error.status = response.status;
        throw error;
    }
    return data;
}

// =====================================================================
//  CONNEXION / INSCRIPTION
// =====================================================================
function showAuthTab(tab) {
    $('login-form').hidden = tab !== 'login';
    $('register-form').hidden = tab !== 'register';
    $('tab-login').classList.toggle('active', tab === 'login');
    $('tab-register').classList.toggle('active', tab === 'register');
}

async function doLogin() {
    const username = $('login-username').value.trim();
    const password = $('login-password').value;
    if (!username || !password) {
        toast('Entrez votre identifiant et votre mot de passe', 'error');
        return;
    }
    try {
        const data = await api('/auth-service/auth/login', {
            method: 'POST',
            body: JSON.stringify({ username, password })
        });
        token = data.token;
        user = { username: data.username, fullName: data.fullName, role: data.role, doctorId: data.doctorId || 0 };
        localStorage.setItem('medirdv', JSON.stringify({ token, user }));
        startApp();
    } catch (e) {
        toast(e.message, 'error');
    }
}

async function doRegister() {
    const body = {
        fullName: $('reg-fullname').value.trim(),
        username: $('reg-username').value.trim(),
        email: $('reg-email').value.trim(),
        password: $('reg-password').value
    };
    try {
        await api('/auth-service/auth/register', { method: 'POST', body: JSON.stringify(body) });
        toast('Compte créé ! Vous pouvez vous connecter.', 'success');
        $('login-username').value = body.username;
        $('login-password').value = '';
        showAuthTab('login');
    } catch (e) {
        toast(e.message, 'error');
    }
}

function logout(message) {
    token = null;
    user = null;
    localStorage.removeItem('medirdv');
    clearInterval(notificationTimer);
    toastedCount = null;
    seenCount = null;
    $('app-screen').hidden = true;
    $('auth-screen').hidden = false;
    $('chat-panel').hidden = true;
    $('chat-messages').innerHTML = '';
    if (message) {
        toast(message, 'error');
    }
}

// Le JWT contient une date d'expiration : on la lit pour savoir si la session est encore valide
function isTokenValid(jwt) {
    try {
        const payload = JSON.parse(atob(jwt.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
        return payload.exp * 1000 > Date.now();
    } catch (e) {
        return false;
    }
}

// =====================================================================
//  DEMARRAGE DE L'APPLICATION
// =====================================================================
function startApp() {
    $('auth-screen').hidden = true;
    $('app-screen').hidden = false;
    $('user-name').textContent = user.fullName;
    $('user-role').textContent = ({ ADMIN: 'Administrateur', DOCTOR: 'Médecin' })[user.role] || 'Patient';
    $('user-avatar').textContent = user.fullName.charAt(0).toUpperCase();

    // Le menu depend du role
    const isDoctor = user.role === 'DOCTOR';
    const tabs = isDoctor
        ? [['appointments', 'Mes rendez-vous', 'calendar'], ['profile', 'Mon profil', 'edit']]
        : user.role === 'ADMIN'
        ? [['dashboard', 'Tableau de bord', 'chart'], ['manage', 'Médecins', 'stethoscope'], ['appointments', 'Rendez-vous', 'calendar'],
           ['notifications', 'Notifications', 'bell'], ['audit', 'Journal Kafka', 'log']]
        : [['doctors', 'Médecins', 'stethoscope'], ['appointments', 'Mes rendez-vous', 'calendar'], ['notifications', 'Notifications', 'bell']];

    $('nav').innerHTML = tabs.map(t =>
        `<button id="nav-${t[0]}" onclick="navigate('${t[0]}')">${ic(t[2])}${t[1]}<span class="count" id="count-${t[0]}" hidden></span></button>`
    ).join('');

    navigate(tabs[0][0]);

    // Le chatbot et les notifications sont reserves aux patients et a l'admin
    $('chat-fab').hidden = isDoctor;
    if (isDoctor) {
        return;
    }

    // Message de bienvenue du chatbot
    addBotMessage('Bonjour ' + user.fullName.split(' ')[0] + ' ! Décrivez-moi vos symptômes ou demandez par exemple « liste des médecins » ou « mes rendez-vous ».');

    // On verifie les nouvelles notifications toutes les 6 secondes
    checkNotifications();
    clearInterval(notificationTimer);
    notificationTimer = setInterval(checkNotifications, 6000);
}

function navigate(view) {
    currentView = view;
    document.querySelectorAll('#nav button').forEach(b => b.classList.remove('active'));
    const button = $('nav-' + view);
    if (button) {
        button.classList.add('active');
    }
    $('view').innerHTML = '<p class="muted">Chargement…</p>';
    const pages = {
        doctors: showDoctors,
        appointments: showAppointments,
        notifications: showNotifications,
        dashboard: showDashboard,
        manage: showManageDoctors,
        audit: showAudit,
        profile: showMyProfile
    };
    pages[view]();
}

function showError(e) {
    $('view').innerHTML = `<div class="card empty">${esc(e.message)}</div>`;
}

function emptyBox(text) {
    return `<div class="card empty">${text}</div>`;
}

// =====================================================================
//  PATIENT : LISTE DES MEDECINS + RESERVATION
// =====================================================================
let allDoctors = [];
let adminDoctors = [];
let selectedSpecialty = '';
let specialtiesList = [];

let doctorSearch = '';

// Etape 1 : liste des medecins (on garde recherche et filtre quand on revient du detail)
async function showDoctors() {
    try {
        allDoctors = await api('/doctor-service/doctors');
    } catch (e) {
        return showError(e);
    }
    selectedSpecialty = '';
    doctorSearch = '';
    specialtiesList = [...new Set(allDoctors.map(d => d.specialty))];
    renderDoctorList();
}

function renderDoctorList() {
    $('view').innerHTML = `
        <div class="page-title"><h2>Trouvez votre médecin</h2></div>
        <div class="filters">
            <input id="doctor-search" placeholder="Rechercher un médecin…" value="${esc(doctorSearch)}" oninput="renderDoctorCards()">
            <button class="chip ${selectedSpecialty ? '' : 'active'}" onclick="filterSpecialty(-1, this)">Toutes</button>
            ${specialtiesList.map((s, i) => `<button class="chip ${s === selectedSpecialty ? 'active' : ''}" onclick="filterSpecialty(${i}, this)">${esc(s)}</button>`).join('')}
        </div>
        <div class="grid" id="doctor-grid"></div>`;
    renderDoctorCards();
}

function filterSpecialty(index, button) {
    selectedSpecialty = index < 0 ? '' : specialtiesList[index];
    document.querySelectorAll('.filters .chip').forEach(c => c.classList.remove('active'));
    button.classList.add('active');
    renderDoctorCards();
}

function avatar(d) {
    return `<div class="doctor-avatar" style="background:${AVATAR_COLORS[d.id % AVATAR_COLORS.length]}">${esc(d.name.replace('Dr. ', '').charAt(0))}</div>`;
}

function renderDoctorCards() {
    doctorSearch = $('doctor-search').value;
    const search = doctorSearch.toLowerCase();
    const list = allDoctors.filter(d =>
        (!selectedSpecialty || d.specialty === selectedSpecialty) &&
        d.name.toLowerCase().includes(search));

    if (list.length === 0) {
        $('doctor-grid').innerHTML = '<p class="muted">Aucun médecin trouvé.</p>';
        return;
    }
    $('doctor-grid').innerHTML = list.map(d => `
        <div class="card doctor-card">
            <div class="doctor-head">
                ${avatar(d)}
                <div>
                    <h3>${esc(d.name)}</h3>
                    <span class="badge spec">${esc(d.specialty)}</span>
                </div>
            </div>
            <button class="btn" onclick="showDoctorDetail(${d.id})">Choisir ce médecin</button>
        </div>`).join('');
}

// Etape 2 : fiche du medecin + creneaux libres (ou retour a la liste)
function showDoctorDetail(doctorId) {
    const d = allDoctors.find(x => x.id === doctorId);
    const row = (label, value) => `<div><dt>${label}</dt><dd>${value ? esc(value) : '<span class="muted">Non renseigné</span>'}</dd></div>`;
    $('view').innerHTML = `
        <button class="btn ghost small back" onclick="renderDoctorList()">${ic('arrow-left')}Retour à la liste des médecins</button>
        <div class="card doctor-detail">
            <div class="doctor-head">
                ${avatar(d)}
                <div><h2>${esc(d.name)}</h2><span class="badge spec">${esc(d.specialty)}</span></div>
            </div>
            <p>${d.bio ? esc(d.bio) : '<span class="muted">Aucune présentation.</span>'}</p>
            <dl class="info">
                ${row('Téléphone', d.phone)}
                ${row('Adresse', d.address)}
                ${row('Expérience', d.experienceYears ? d.experienceYears + ' ans' : '')}
                ${row('Tarif', Number(d.consultationFee) ? d.consultationFee + ' TND' : '')}
            </dl>
        </div>
        <h3>Créneaux disponibles</h3>
        <div id="slots-${d.id}"><p class="muted">Chargement…</p></div>`;
    loadSlots(doctorId);
}

// Charge les creneaux libres d'un medecin et les regroupe par jour
async function loadSlots(doctorId) {
    const box = $('slots-' + doctorId);
    if (!box) {
        return;
    }
    try {
        const slots = await api(`/doctor-service/doctors/${doctorId}/slots?availableOnly=true`);
        const doctor = allDoctors.find(d => d.id === doctorId);
        if (slots.length === 0) {
            box.innerHTML = '<p class="muted">Aucun créneau libre pour le moment. Choisissez un autre médecin.</p>';
            return;
        }
        const byDay = {};
        slots.forEach(s => {
            const day = formatDay(s.dateTime);
            (byDay[day] = byDay[day] || []).push(s);
        });
        box.innerHTML = Object.keys(byDay).map(day => `
            <div class="day-label">${esc(day)}</div>
            <div class="slot-list">
                ${byDay[day].map(s => `<button class="slot" onclick="bookByRef(${keep({ doctorId, slotId: s.id, doctorName: doctor.name, dateTime: s.dateTime })})">${formatTime(s.dateTime)}</button>`).join('')}
            </div>`).join('');
    } catch (e) {
        box.innerHTML = `<p class="muted">${esc(e.message)}</p>`;
    }
}

function bookByRef(ref) {
    const b = stash[ref];
    bookSlot(b.doctorId, b.slotId, b.doctorName, b.dateTime);
}

// Reservation (utilisee par la liste des medecins ET par le chatbot)
async function bookSlot(doctorId, slotId, doctorName, dateTime) {
    const ok = await confirmModal('Confirmer le rendez-vous',
        `Avec <b>${esc(doctorName)}</b><br>le <b>${esc(formatFull(dateTime))}</b>`);
    if (!ok) {
        return false;
    }
    try {
        await api('/appointment-service/appointments', {
            method: 'POST',
            body: JSON.stringify({ doctorId, slotId, patientName: user.fullName })
        });
        toast(' Rendez-vous confirmé avec ' + doctorName, 'success');
        // on rafraichit la page courante
        if (currentView === 'doctors') {
            loadSlots(doctorId);
        } else if (currentView === 'appointments') {
            showAppointments();
        }
        setTimeout(checkNotifications, 1500);
        return true;
    } catch (e) {
        if (e.status === 409) {
            toast("Ce créneau vient d'être réservé par quelqu'un d'autre.", 'error');
        } else {
            toast(e.message, 'error');
        }
        return false;
    }
}

// =====================================================================
//  RENDEZ-VOUS (patient : les siens / admin : tous)
// =====================================================================
let apptFilter = 'ALL';
function setApptFilter(k) { apptFilter = k; showAppointments(); }

async function showAppointments() {
    const isAdmin = user.role === 'ADMIN';
    const isDoctor = user.role === 'DOCTOR';
    let list;
    try {
        list = await api('/appointment-service/appointments' + (isAdmin ? '' : isDoctor ? '/doctor' : '/me'));
    } catch (e) {
        return showError(e);
    }
    const title = isAdmin ? 'Tous les rendez-vous' : isDoctor ? 'Rendez-vous de mes patients' : 'Mes rendez-vous';
    if (list.length === 0) {
        $('view').innerHTML = `<div class="page-title"><h2>${title}</h2></div>` +
            emptyBox("Aucun rendez-vous pour l'instant.");
        return;
    }
    const shown = list.filter(a => apptFilter === 'ALL' || a.status === apptFilter);
    const chips = [['ALL', 'Tous'], ['CONFIRMED', 'Confirmés'], ['CANCELLED', 'Annulés']].map(([k, l]) =>
        `<button class="chip ${apptFilter === k ? 'active' : ''}" onclick="setApptFilter('${k}')">${l}</button>`).join('');
    $('view').innerHTML = `
        <div class="page-title"><h2>${title}</h2><span class="muted">${shown.length} rendez-vous</span></div>
        <div class="filters">${chips}</div>
        <div class="list">
            ${shown.map(a => `
                <div class="card row-card">
                    <div class="row-main">
                        <b>${esc(isDoctor ? a.patientName : a.doctorName)}</b>
                        <small>${esc(formatFull(a.slotTime))}${isAdmin ? ' · Patient : ' + esc(a.patientName) : ''}</small>
                    </div>
                    <span class="badge ${a.status === 'CONFIRMED' ? 'ok' : 'off'}">${a.status === 'CONFIRMED' ? 'Confirmé' : 'Annulé'}</span>
                    ${a.status === 'CONFIRMED' && !isDoctor ? `<button class="btn small danger" onclick="cancelAppointment(${a.id})">${ic('x')}Annuler</button>` : ''}
                </div>`).join('')}
        </div>`;
}

async function cancelAppointment(id) {
    const ok = await confirmModal('Annuler le rendez-vous', 'Voulez-vous vraiment annuler ce rendez-vous ? Le créneau redeviendra libre.');
    if (!ok) {
        return false;
    }
    try {
        await api(`/appointment-service/appointments/${id}/cancel`, { method: 'PUT' });
        toast('Rendez-vous annulé', 'success');
        if (currentView === 'appointments') {
            showAppointments();
        } else if (currentView === 'dashboard') {
            showDashboard();
        }
        setTimeout(checkNotifications, 1500);
        return true;
    } catch (e) {
        toast(e.message, 'error');
        return false;
    }
}

// =====================================================================
//  NOTIFICATIONS (service WebFlux)
// =====================================================================
async function showNotifications() {
    let list;
    try {
        list = await api('/notification-service/notifications');
    } catch (e) {
        return showError(e);
    }
    toastedCount = list.length;
    seenCount = list.length;
    updateNotificationBadge(0);

    $('view').innerHTML = `<div class="page-title"><h2>Notifications</h2><span class="muted">${list.length} au total</span></div>` +
        (list.length === 0 ? emptyBox('Aucune notification pour le moment.') :
            `<div class="list">${list.map(n => `
                <div class="card row-card">
                    <div class="row-main">
                        <b>${esc(n.message)}</b>
                        <small>${new Date(n.createdAt).toLocaleString('fr-FR')}</small>
                    </div>
                </div>`).join('')}</div>`);
}

// Appelee toutes les 6 secondes : affiche une alerte quand une nouvelle notification arrive
async function checkNotifications() {
    if (!token) {
        return;
    }
    try {
        const list = await api('/notification-service/notifications');
        if (toastedCount === null) {
            // premier appel : on memorise simplement ce qui existe deja
            toastedCount = list.length;
            seenCount = list.length;
        } else if (list.length > toastedCount) {
            toast('' + list[0].message);   // list[0] = la plus recente
            toastedCount = list.length;
        }
        if (currentView === 'notifications' && list.length !== seenCount) {
            showNotifications();
            return;
        }
        updateNotificationBadge(list.length - seenCount);
    } catch (e) {
        // on ignore : le service de notification est peut-etre arrete
    }
}

function updateNotificationBadge(newOnes) {
    const badge = $('count-notifications');
    if (!badge) {
        return;
    }
    badge.hidden = newOnes <= 0;
    badge.textContent = newOnes;
}

// =====================================================================
//  ADMIN : TABLEAU DE BORD
// =====================================================================
async function showDashboard() {
    let doctors, appointments, notifications;
    try {
        [doctors, appointments, notifications] = await Promise.all([
            api('/doctor-service/doctors'),
            api('/appointment-service/appointments'),
            api('/notification-service/notifications')
        ]);
    } catch (e) {
        return showError(e);
    }
    const confirmed = appointments.filter(a => a.status === 'CONFIRMED').length;
    const cancelled = appointments.length - confirmed;

    $('view').innerHTML = `
        <div class="page-title"><h2>Tableau de bord</h2></div>
        <div class="stats">
            <div class="stat s1"><div class="num">${doctors.length}</div><div class="lbl">Médecins</div></div>
            <div class="stat s2"><div class="num">${confirmed}</div><div class="lbl">Rendez-vous confirmés</div></div>
            <div class="stat s3"><div class="num">${cancelled}</div><div class="lbl">Rendez-vous annulés</div></div>
            <div class="stat s4"><div class="num">${notifications.length}</div><div class="lbl">Notifications envoyées</div></div>
        </div>
        <div class="card">
            <h3>Derniers rendez-vous</h3>
            ${appointments.length === 0 ? '<p class="muted">Aucun rendez-vous pour le moment.</p>' : `
            <div class="table-wrap"><table>
                <tr><th>Patient</th><th>Médecin</th><th>Date</th><th>Statut</th></tr>
                ${appointments.slice(0, 8).map(a => `
                    <tr>
                        <td>${esc(a.patientName)}</td>
                        <td>${esc(a.doctorName)}</td>
                        <td>${esc(formatFull(a.slotTime))}</td>
                        <td><span class="badge ${a.status === 'CONFIRMED' ? 'ok' : 'off'}">${a.status === 'CONFIRMED' ? 'Confirmé' : 'Annulé'}</span></td>
                    </tr>`).join('')}
            </table></div>`}
        </div>`;
}

// =====================================================================
//  ADMIN : GESTION DES MEDECINS ET DES CRENEAUX
// =====================================================================
async function showManageDoctors() {
    let doctors;
    try {
        doctors = await api('/doctor-service/doctors');
    } catch (e) {
        return showError(e);
    }
    adminDoctors = doctors;
    $('view').innerHTML = `
        <div class="page-title"><h2>Gestion des médecins</h2></div>
        <div class="card" style="margin-bottom:22px">
            <h3>Ajouter un médecin</h3>
            <div class="inline-form">
                <div><label>Nom</label><input id="new-doctor-name" placeholder="Dr. Prénom Nom"></div>
                <div><label>Spécialité</label><input id="new-doctor-specialty" placeholder="Cardiologie"></div>
                <button class="btn" onclick="addDoctor()">${ic('plus')}Ajouter</button>
            </div>
        </div>
        ${doctors.map(d => `
            <div class="card admin-doctor">
                <div class="doctor-head">
                    <div class="doctor-avatar" style="background:${AVATAR_COLORS[d.id % AVATAR_COLORS.length]}">${esc(d.name.replace('Dr. ', '').charAt(0))}</div>
                    <div><h3>${esc(d.name)}</h3><span class="badge spec">${esc(d.specialty)}</span></div>
                    <div class="actions">
                        <button class="btn small ghost" onclick="toggleAdminEdit(${d.id})">${ic('edit')}Détails</button>
                        <button class="btn small ghost" onclick="toggleAdminSlots(${d.id})">${ic('calendar')}Créneaux</button>
                        <button class="btn small danger" onclick="deleteDoctor(${d.id})">${ic('trash')}Supprimer</button>
                    </div>
                </div>
                <div class="panel" id="admin-edit-${d.id}" hidden></div>
                <div class="panel" id="admin-slots-${d.id}" hidden></div>
            </div>`).join('')}`;
}

async function addDoctor() {
    const name = $('new-doctor-name').value.trim();
    const specialty = $('new-doctor-specialty').value.trim();
    if (!name || !specialty) {
        toast('Nom et spécialité obligatoires', 'error');
        return;
    }
    try {
        await api('/doctor-service/doctors', { method: 'POST', body: JSON.stringify({ name, specialty }) });
        toast('Médecin ajouté', 'success');
        showManageDoctors();
    } catch (e) {
        toast(e.message, 'error');
    }
}

async function deleteDoctor(id) {
    const name = adminDoctors.find(d => d.id === id).name;
    const ok = await confirmModal('Supprimer le médecin', 'Supprimer <b>' + esc(name) + '</b> et tous ses créneaux ?');
    if (!ok) {
        return;
    }
    try {
        await api('/doctor-service/doctors/' + id, { method: 'DELETE' });
        toast('Médecin supprimé', 'success');
        showManageDoctors();
    } catch (e) {
        toast(e.message, 'error');
    }
}

// Formulaire de fiche medecin (admin ET medecin connecte)
function doctorFormHtml(d, closable) {
    const id = d.id;
    const field = (key, label, value, type = 'text') =>
        `<div><label>${label}</label><input id="edit-${key}-${id}" type="${type}" value="${esc(value)}"></div>`;
    return `
        <h3>Détails du médecin</h3>
        <div class="form-grid">
            ${field('name', 'Nom', d.name)}
            ${field('specialty', 'Spécialité', d.specialty)}
            ${field('phone', 'Téléphone', d.phone)}
            ${field('address', 'Adresse', d.address)}
            ${field('years', 'Expérience (ans)', d.experienceYears ?? 0, 'number')}
            ${field('fee', 'Tarif (TND)', d.consultationFee ?? 0, 'number')}
        </div>
        <label>Biographie</label>
        <textarea id="edit-bio-${id}" rows="3">${esc(d.bio)}</textarea>
        <div class="modal-actions">
            ${closable ? `<button class="btn ghost small" onclick="toggleAdminEdit(${id})">Fermer</button>` : ''}
            <button class="btn small" onclick="saveDoctor(${id})">Enregistrer</button>
        </div>`;
}

// Admin : creer le compte de connexion du medecin
function accountFormHtml(d) {
    return `
        <h3 style="margin-top:20px">Compte de connexion</h3>
        <div class="form-grid">
            <div><label>Identifiant</label><input id="acc-username-${d.id}" placeholder="dr.nom"></div>
            <div><label>Email</label><input id="acc-email-${d.id}" type="email" placeholder="dr.nom@clinique.tn"></div>
            <div><label>Mot de passe</label><input id="acc-password-${d.id}" type="password" placeholder="4 caractères minimum"></div>
        </div>
        <div class="modal-actions"><button class="btn small" onclick="createDoctorAccount(${d.id})">Créer le compte</button></div>`;
}

async function createDoctorAccount(id) {
    const v = k => $(`acc-${k}-${id}`).value.trim();
    const d = adminDoctors.find(x => x.id === id);
    try {
        await api('/auth-service/auth/doctors', {
            method: 'POST',
            body: JSON.stringify({ doctorId: id, fullName: d.name, username: v('username'), email: v('email'), password: $(`acc-password-${id}`).value })
        });
        toast('Compte créé pour ' + d.name, 'success');
        ['username', 'email', 'password'].forEach(k => { $(`acc-${k}-${id}`).value = ''; });
    } catch (e) {
        toast(e.message, 'error');
    }
}

// Medecin connecte : son propre profil
async function showMyProfile() {
    try {
        const d = await api('/doctor-service/doctors/' + user.doctorId);
        $('view').innerHTML = `<div class="page-title"><h2>Mon profil</h2></div><div class="card">${doctorFormHtml(d, false)}</div>`;
    } catch (e) {
        showError(e);
    }
}

// Fiche detaillee d'un medecin : consultation + modification (PUT)
function toggleAdminEdit(doctorId) {
    const panel = $('admin-edit-' + doctorId);
    if (!panel.hidden) {
        panel.hidden = true;
        return;
    }
    const d = adminDoctors.find(x => x.id === doctorId);
    panel.innerHTML = doctorFormHtml(d, true) + accountFormHtml(d);
    panel.hidden = false;
}

async function saveDoctor(id) {
    const v = k => $(`edit-${k}-${id}`).value.trim();
    const body = {
        name: v('name'), specialty: v('specialty'), phone: v('phone'), address: v('address'), bio: v('bio'),
        experienceYears: Number(v('years')) || 0, consultationFee: Number(v('fee')) || 0
    };
    if (!body.name || !body.specialty) {
        toast('Nom et spécialité obligatoires', 'error');
        return;
    }
    try {
        await api('/doctor-service/doctors/' + id, { method: 'PUT', body: JSON.stringify(body) });
        toast(currentView === 'profile' ? 'Profil mis à jour' : 'Médecin modifié', 'success');
        currentView === 'profile' ? showMyProfile() : showManageDoctors();
    } catch (e) {
        toast(e.message, 'error');
    }
}

async function toggleAdminSlots(doctorId) {
    const panel = $('admin-slots-' + doctorId);
    if (!panel.hidden) {
        panel.hidden = true;
        return;
    }
    panel.hidden = false;
    renderAdminSlots(doctorId);
}

async function renderAdminSlots(doctorId) {
    const panel = $('admin-slots-' + doctorId);
    let slots;
    try {
        slots = await api(`/doctor-service/doctors/${doctorId}/slots`);
    } catch (e) {
        panel.innerHTML = esc(e.message);
        return;
    }
    const upcoming = slots.filter(s => new Date(s.dateTime) > new Date());
    const tomorrow = new Date(Date.now() + 86400000).toISOString().substring(0, 10);

    panel.innerHTML = `
        <h3>Ajouter des créneaux</h3>
        <label>Date</label>
        <input type="date" id="slot-date-${doctorId}" value="${tomorrow}" style="max-width:220px">
        <label>Heures</label>
        <div class="hours" id="slot-hours-${doctorId}">
            ${[8, 9, 10, 11, 14, 15, 16, 17].map(h => `<label><input type="checkbox" value="${h}"> ${h}h00</label>`).join('')}
        </div>
        <button class="btn small" onclick="addSlots(${doctorId})">${ic('plus')}Ajouter les créneaux cochés</button>

        <h3 style="margin-top:20px">Créneaux à venir (${upcoming.length})</h3>
        ${upcoming.length === 0 ? '<p class="muted">Aucun créneau à venir.</p>' : `
        <div class="slot-list">
            ${upcoming.map(s => `
                <span class="slot ${s.booked ? 'booked' : ''} slot-admin">
                    ${esc(new Date(s.dateTime).toLocaleDateString('fr-FR', { day: '2-digit', month: '2-digit' }))} ${formatTime(s.dateTime)}
                    ${s.booked ? '(réservé)' : `<button onclick="deleteSlot(${doctorId}, ${s.id})" title="Supprimer" aria-label="Supprimer">${ic('x')}</button>`}
                </span>`).join('')}
        </div>`}`;
}

async function addSlots(doctorId) {
    const date = $('slot-date-' + doctorId).value;
    const hours = [...document.querySelectorAll(`#slot-hours-${doctorId} input:checked`)].map(i => i.value);
    if (!date || hours.length === 0) {
        toast('Choisissez une date et au moins une heure', 'error');
        return;
    }
    let added = 0;
    for (const hour of hours) {
        try {
            await api(`/doctor-service/doctors/${doctorId}/slots`, {
                method: 'POST',
                body: JSON.stringify({ dateTime: date + 'T' + hour.padStart(2, '0') + ':00:00' })
            });
            added++;
        } catch (e) {
            // 409 = creneau deja existant : on continue avec les autres
        }
    }
    toast(added + ' créneau(x) ajouté(s)', 'success');
    renderAdminSlots(doctorId);
}

async function deleteSlot(doctorId, slotId) {
    try {
        await api(`/doctor-service/doctors/${doctorId}/slots/${slotId}`, { method: 'DELETE' });
        renderAdminSlots(doctorId);
    } catch (e) {
        toast(e.message, 'error');
    }
}

// =====================================================================
//  ADMIN : JOURNAL D'ACTIVITE (alimente par Kafka)
// =====================================================================
async function showAudit() {
    let list;
    try {
        list = await api('/notification-service/notifications/audit');
    } catch (e) {
        return showError(e);
    }
    $('view').innerHTML = `
        <div class="page-title"><h2>Journal d'activité (Kafka)</h2></div>` +
        (list.length === 0
            ? emptyBox("Aucun événement. Kafka est optionnel : lancez-le avec <code>docker compose up -d</code> puis démarrez les services avec <code>KAFKA_ENABLED=true</code>.")
            : `<div class="card table-wrap"><table>
                <tr><th>Date</th><th>Événement</th><th>Patient</th><th>Médecin</th><th>Créneau</th></tr>
                ${list.map(l => `
                    <tr>
                        <td>${new Date(l.receivedAt).toLocaleString('fr-FR')}</td>
                        <td><span class="badge ${l.eventType === 'CONFIRMED' ? 'ok' : 'off'}">${esc(l.eventType)}</span></td>
                        <td>${esc(l.patientName)}</td>
                        <td>${esc(l.doctorName)}</td>
                        <td>${esc(l.slotTime)}</td>
                    </tr>`).join('')}
            </table></div>`);
}

// =====================================================================
//  CHATBOT
// =====================================================================
function toggleChat() {
    $('chat-panel').hidden = !$('chat-panel').hidden;
    if (!$('chat-panel').hidden) {
        $('chat-text').focus();
    }
}

function scrollChat() {
    const box = $('chat-messages');
    box.scrollTop = box.scrollHeight;
}

function addUserMessage(text) {
    const div = document.createElement('div');
    div.className = 'msg user';
    div.textContent = text;
    $('chat-messages').appendChild(div);
    scrollChat();
}

function addBotMessage(text) {
    const div = document.createElement('div');
    div.className = 'msg bot';
    div.textContent = text;
    $('chat-messages').appendChild(div);
    scrollChat();
    return div;
}

function quickChat(text) {
    $('chat-text').value = text;
    sendChat();
}

async function sendChat() {
    const input = $('chat-text');
    const text = input.value.trim();
    if (!text) {
        return;
    }
    input.value = '';
    addUserMessage(text);
    const typing = addBotMessage('Je réfléchis…');
    typing.classList.add('typing');

    try {
        const r = await api('/ai-assistant-service/assistant/chat', {
            method: 'POST',
            body: JSON.stringify({ message: text })
        });
        typing.remove();
        renderBotAnswer(r);
    } catch (e) {
        typing.remove();
        addBotMessage('Désolé, je ne peux pas répondre pour le moment : ' + e.message);
    }
}

// Affiche la reponse du chatbot : texte + creneaux cliquables + rendez-vous
function renderBotAnswer(r) {
    const div = document.createElement('div');
    div.className = 'msg bot';
    if (r.urgency === 'EMERGENCY') {
        div.classList.add('emergency');
    } else if (r.urgency === 'URGENT') {
        div.classList.add('urgent');
    }

    let html = esc(r.reply);

    // Creneaux proposes : un clic = reservation
    if (r.suggestions && r.suggestions.length > 0) {
        html += '<div class="chat-slots">' + r.suggestions.map(s =>
            `<button class="chat-slot" onclick="bookFromChat(${keep({ doctorId: s.doctorId, slotId: s.slotId, doctorName: s.doctorName, dateTime: s.dateTime })})">
                <b>${esc(s.doctorName)}</b> · ${esc(s.specialty)}<br>${esc(formatFull(s.dateTime))}
            </button>`).join('') + '</div>';
    }

    // Rendez-vous du patient (avec bouton Annuler)
    if (r.appointments && r.appointments.length > 0) {
        html += '<div class="chat-slots">' + r.appointments.map(a =>
            `<div class="chat-appt">
                <span><b>${esc(a.doctorName)}</b><br>${esc(formatFull(a.slotTime))}<br>
                ${a.status === 'CONFIRMED' ? 'Confirmé' : 'Annulé'}</span>
                ${a.status === 'CONFIRMED' ? `<button class="btn small danger" onclick="cancelFromChat(${a.id})">${ic('x')}Annuler</button>` : ''}
            </div>`).join('') + '</div>';
    }

    // D'ou vient la reponse ?
    const sources = {
        BOT: 'Données de la clinique',
        LOCAL: 'Assistant local',
        LOCAL_SAFETY: 'Alerte de sécurité'
    };
    const source = r.source && r.source.startsWith('AI:') ? 'Intelligence artificielle' : sources[r.source];
    if (source) {
        html += `<span class="source">${source}</span>`;
    }
    if (r.disclaimer) {
        html += `<span class="disclaimer">${esc(r.disclaimer)}</span>`;
    }
    div.innerHTML = html;
    $('chat-messages').appendChild(div);
    scrollChat();
}

async function bookFromChat(ref) {
    const b = stash[ref];
    const ok = await bookSlot(b.doctorId, b.slotId, b.doctorName, b.dateTime);
    if (ok) {
        addBotMessage('Votre rendez-vous avec ' + b.doctorName + ' le ' + formatFull(b.dateTime) + ' est confirmé. Une notification vous a été envoyée.');
    }
}

async function cancelFromChat(id) {
    const ok = await cancelAppointment(id);
    if (ok) {
        addBotMessage('Votre rendez-vous a bien été annulé. Le créneau est de nouveau disponible.');
    }
}

// =====================================================================
//  AU CHARGEMENT DE LA PAGE
// =====================================================================
$('login-password').addEventListener('keydown', e => { if (e.key === 'Enter') doLogin(); });

// Session deja ouverte ? (le token est garde dans le navigateur)
try {
    const saved = JSON.parse(localStorage.getItem('medirdv') || 'null');
    if (saved && saved.token && isTokenValid(saved.token)) {
        token = saved.token;
        user = saved.user;
        startApp();
    }
} catch (e) { /* stockage indisponible */ }

// Les onclick="..." du HTML generé ont besoin de fonctions globales (le script est un module)
Object.assign(window, {
    showAuthTab, doLogin, doRegister, logout, navigate, filterSpecialty, renderDoctorCards, loadSlots,
    bookByRef, showDoctorDetail, renderDoctorList, renderDoctorCards, cancelAppointment, setApptFilter, addDoctor, deleteDoctor, toggleAdminSlots, toggleAdminEdit, saveDoctor, createDoctorAccount, addSlots,
    deleteSlot, toggleChat, quickChat, sendChat, bookFromChat, cancelFromChat
});
