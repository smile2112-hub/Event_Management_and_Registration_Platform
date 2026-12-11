import { useEffect, useState } from "react";
import { api } from "./api.js";

/** Returns a fresh event form model so editors never share nested mutable state. */
function createEmptyEvent() {
  return {
    name: "",
    slug: "",
    description: "",
    category: "",
    eventDate: "",
    startTime: "",
    endTime: "",
    venue: "",
    online: false,
    contactEmail: "",
    contactPhone: "",
    bannerUrl: "",
    themePrimary: "#2f725c",
    themeFont: "DM Sans",
    published: false,
    registrationStart: "",
    registrationEnd: "",
    capacity: "",
    sections: [
      { id: crypto.randomUUID(), type: "about", heading: "About the event", content: "", items: [] },
    ],
    fields: [
      { id: "fullName", label: "Full name", type: "short-text", required: true, options: [] },
      { id: "email", label: "Email", type: "email", required: true, options: [] },
    ],
    ticketCategories: [{ name: "General", quantity: 100 }],
  };
}

/** Navigates to a browser route using the server's React page fallback. */
function go(path) {
  window.location.assign(path);
}

/** Provides shared navigation and account actions for private application pages. */
function Shell({ children, organization }) {
  return (
    <div className="app-shell">
      <header className="topbar">
        <a className="brand" href="/" onClick={(event) => { event.preventDefault(); go("/"); }}>
          <span className="brand-mark">g</span> gatherwell
        </a>
        <div className="topbar-actions">
          {organization && <span className="org-label">{organization.name}</span>}
          {organization && <button className="button button-quiet" onClick={async () => {
            try { await api("/auth/logout", { method: "POST" }); go("/login"); }
            catch (error) { window.alert(error.message); }
          }}>Sign out</button>}
        </div>
      </header>
      {children}
    </div>
  );
}

/**
 * Provides organization sign-up and sign-in forms.
 * On success it starts a session and opens the dashboard; errors stay on the form.
 */
function AuthPage({ mode }) {
  const [values, setValues] = useState({ name: "", email: "", phone: "", password: "", description: "" });
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  /** Submits the selected auth action and reports API errors beside the form. */
  async function submit(event) {
    event.preventDefault();
    setError("");
    setBusy(true);
    try {
      await api(mode === "register" ? "/auth/register" : "/auth/login", {
        method: "POST",
        body: JSON.stringify(values),
      });
      if (mode === "register") {
        await api("/auth/login", {
          method: "POST",
          body: JSON.stringify({ email: values.email, password: values.password }),
        });
      }
      go("/dashboard");
    } catch (requestError) {
      setError(requestError.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <Shell>
      <main className="auth-layout">
        <section className="card auth-card">
          <span className="eyebrow">{mode === "register" ? "GET STARTED" : "WELCOME BACK"}</span>
          <h2>{mode === "register" ? "Create your organization" : "Sign in to your space"}</h2>
          <p className="muted">{mode === "register" ? "Set up your event workspace in a moment." : "Your events are right where you left them."}</p>
          {error && <div className="alert" role="alert">{error}</div>}
          <form className="stack-form" onSubmit={submit}>
            {mode === "register" && <>
              <label>Organization name<input required value={values.name} onChange={(e) => setValues({ ...values, name: e.target.value })} /></label>
              <label>Phone<input value={values.phone} onChange={(e) => setValues({ ...values, phone: e.target.value })} /></label>
              <label>Organization logo URL<input type="url" value={values.logoUrl || ""} onChange={(e) => setValues({ ...values, logoUrl: e.target.value })} placeholder="https://…" /></label>
              <label>Short description<textarea rows="2" value={values.description} onChange={(e) => setValues({ ...values, description: e.target.value })} /></label>
            </>}
            <label>Email address<input required type="email" autoComplete="email" value={values.email} onChange={(e) => setValues({ ...values, email: e.target.value })} /></label>
            <label>Password<input required minLength="8" type="password" autoComplete={mode === "register" ? "new-password" : "current-password"} value={values.password} onChange={(e) => setValues({ ...values, password: e.target.value })} /></label>
            <button className="button button-primary full-width" disabled={busy}>{busy ? "Please wait…" : mode === "register" ? "Create account" : "Sign in"}</button>
          </form>
          <p className="switch-auth">{mode === "register" ? "Already have a workspace?" : "New to Gatherwell?"} <a href={mode === "register" ? "/login" : "/register"}>{mode === "register" ? "Sign in" : "Create an account"}</a></p>
        </section>
      </main>
    </Shell>
  );
}

/** Loads event totals and recent registrations for the signed-in organization. */
function Dashboard({ organization }) {
  const [dashboard, setDashboard] = useState(null);
  const [error, setError] = useState("");
  useEffect(() => { api("/dashboard").then(setDashboard).catch((e) => setError(e.message)); }, []);

  return (
    <Shell organization={organization}>
      <main className="page-wrap">
        <div className="page-heading">
          <div><span className="eyebrow">YOUR WORKSPACE</span><h1>Good things are gathering.</h1><p className="muted">A clear view of your events and the people coming together.</p></div>
          <button className="button button-primary" onClick={() => go("/events/new")}>＋ Create event</button>
        </div>
        {error && <div className="alert">{error}</div>}
        {!dashboard ? <p className="muted">Loading your workspace…</p> : <>
          <div className="stats-grid">
            <Stat label="Total events" value={dashboard.totalEvents} icon="✦" />
            <Stat label="Active events" value={dashboard.activeEvents} icon="◷" />
            <Stat label="Registrations" value={dashboard.totalRegistrations} icon="♡" />
          </div>
          <section className="content-card">
            <div className="section-heading"><div><span className="eyebrow">YOUR PROGRAMME</span><h2>Events</h2></div></div>
            {dashboard.events.length === 0 ? <EmptyState title="Your first event starts here" text="Create a page, shape your registration form, and invite your community." action={() => go("/events/new")} /> :
              <div className="event-grid">{dashboard.events.map((event) => <EventCard key={event.id} event={event} />)}</div>}
          </section>
          <section className="content-card">
            <div className="section-heading"><div><span className="eyebrow">THE LATEST</span><h2>Recent registrations</h2></div></div>
            {dashboard.recentRegistrations.length === 0 ? <p className="muted">Your guest list will appear here as people register.</p> :
              <div className="table-scroll"><table><thead><tr><th>Guest</th><th>Email</th><th>Ticket</th><th>Registration ID</th></tr></thead><tbody>
                {dashboard.recentRegistrations.map((person) => <tr key={person.registrationCode}><td>{person.participantName}</td><td>{person.participantEmail}</td><td>{person.ticketCategory}</td><td>{person.registrationCode}</td></tr>)}
              </tbody></table></div>}
          </section>
        </>}
      </main>
    </Shell>
  );
}

/** Displays one dashboard count with its label. */
function Stat({ label, value, icon }) {
  return <div className="stat-card"><span className="stat-icon">{icon}</span><span className="muted">{label}</span><strong>{value}</strong></div>;
}

/** Shows the event summary and opens its management page. */
function EventCard({ event }) {
  return <article className="event-card">
    <div className="event-card-banner" style={event.bannerUrl ? { backgroundImage: `linear-gradient(90deg, #11182799, #11182722), url("${event.bannerUrl}")` } : {}}>
      <span className={`status-pill ${event.published ? "status-live" : ""}`}>{event.published ? "Published" : "Draft"}</span>
    </div>
    <div className="event-card-body">
      <span className="eyebrow">{event.category || "EVENT"}</span>
      <h3>{event.name}</h3>
      <p className="muted">{event.eventDate || "Date to be announced"} {event.venue ? `· ${event.venue}` : ""}</p>
      <div className="event-card-footer"><span>{event.registrations} registrations</span><a href={`/events/${event.id}`} onClick={(e) => { e.preventDefault(); go(`/events/${event.id}`); }}>Manage →</a></div>
    </div>
  </article>;
}

/** Gives an empty collection a clear explanation and next step. */
function EmptyState({ title, text, action }) {
  return <div className="empty-state"><span className="empty-icon">✦</span><h3>{title}</h3><p className="muted">{text}</p><button className="button button-secondary" onClick={action}>Create your event</button></div>;
}

/** Creates or edits an event, its page sections, fields, and ticket categories. */
function EventEditor({ organization, eventId }) {
  const [form, setForm] = useState(createEmptyEvent);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [previewOpen, setPreviewOpen] = useState(false);
  const editing = Boolean(eventId);
  useEffect(() => {
    if (editing) api(`/events/${eventId}`).then((event) => setForm({
      ...event,
      capacity: event.capacity || "",
      sections: event.sections || [],
      fields: event.fields || [],
      ticketCategories: event.ticketCategories.map(({ id, name, quantity }) => ({ id, name, quantity })),
      registrationStart: event.registrationStart ? event.registrationStart.slice(0, 16) : "",
      registrationEnd: event.registrationEnd ? event.registrationEnd.slice(0, 16) : "",
    })).catch((e) => setError(e.message));
  }, [eventId, editing]);

  /** Updates one event property without mutating the existing form state. */
  function set(key, value) { setForm((current) => ({ ...current, [key]: value })); }
  /** Updates one property on a section, field, or ticket in the selected list. */
  function updateList(key, index, field, value) {
    set(key, form[key].map((item, i) => i === index ? { ...item, [field]: value } : item));
  }
  /** Adds a new item to an event's editable list. */
  function addItem(key, item) { set(key, [...form[key], item]); }
  /** Removes the selected item while retaining the other list entries. */
  function removeItem(key, index) { set(key, form[key].filter((_, i) => i !== index)); }
  /** Moves a page section one position while keeping its content together. */
  function moveSection(index, direction) {
    const target = index + direction;
    if (target < 0 || target >= form.sections.length) return;
    const sections = [...form.sections];
    [sections[index], sections[target]] = [sections[target], sections[index]];
    set("sections", sections);
  }

  /** Sends validated event state to create or update the event on the server. */
  async function save(event) {
    event.preventDefault();
    setError("");
    setBusy(true);
    const payload = {
      ...form,
      capacity: form.capacity ? Number(form.capacity) : null,
      registrationStart: form.registrationStart ? `${form.registrationStart}:00` : null,
      registrationEnd: form.registrationEnd ? `${form.registrationEnd}:00` : null,
      ticketCategories: form.ticketCategories.map((ticket) => ({
        ...ticket,
        quantity: Number(ticket.quantity),
      })),
    };
    try {
      const saved = await api(editing ? `/events/${eventId}` : "/events", {
        method: editing ? "PUT" : "POST",
        body: JSON.stringify(payload),
      });
      go(`/events/${saved.id}`);
    } catch (e) { setError(e.message); }
    finally { setBusy(false); }
  }

  return <Shell organization={organization}>
    <main className="page-wrap editor-wrap">
      <button className="text-button" onClick={() => go("/dashboard")}>← Back to dashboard</button>
      <div className="page-heading compact"><div><span className="eyebrow">EVENT STUDIO</span><h1>{editing ? "Shape your event" : "Create an event"}</h1><p className="muted">A few thoughtful details make all the difference.</p></div><button type="button" className="button button-outline" onClick={() => setPreviewOpen(!previewOpen)}>{previewOpen ? "Hide preview" : "Preview page ↗"}</button></div>
      {error && <div className="alert">{error}</div>}
      <form className="editor-form" onSubmit={save}>
        <section className="form-panel">
          <PanelTitle number="01" title="The essentials" text="Tell guests what this gathering is about." />
          <div className="form-grid">
            <label className="span-two">Event name<input required value={form.name} onChange={(e) => set("name", e.target.value)} onBlur={() => { if (!form.slug && form.name) set("slug", form.name.toLowerCase().trim().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "")); }} /></label>
            <label>Public URL<input required pattern="[a-z0-9]+(-[a-z0-9]+)*" value={form.slug} onChange={(e) => set("slug", e.target.value)} /><small>gatherwell.test/event/{form.slug || "your-event"}</small></label>
            <label>Category<input value={form.category || ""} onChange={(e) => set("category", e.target.value)} placeholder="Conference, workshop…" /></label>
            <label className="span-two">Short description<textarea rows="3" value={form.description || ""} onChange={(e) => set("description", e.target.value)} /></label>
            <label>Event date<input type="date" value={form.eventDate || ""} onChange={(e) => set("eventDate", e.target.value)} /></label>
            <label>Venue<input value={form.venue || ""} onChange={(e) => set("venue", e.target.value)} placeholder="Address or online platform" /></label>
            <label>Starts at<input type="time" value={form.startTime || ""} onChange={(e) => set("startTime", e.target.value)} /></label>
            <label>Ends at<input type="time" value={form.endTime || ""} onChange={(e) => set("endTime", e.target.value)} /></label>
            <label className="span-two">Banner image URL<input type="url" value={form.bannerUrl || ""} onChange={(e) => set("bannerUrl", e.target.value)} placeholder="https://…" /></label>
            <label>Contact email<input type="email" value={form.contactEmail || ""} onChange={(e) => set("contactEmail", e.target.value)} /></label>
            <label>Contact phone<input value={form.contactPhone || ""} onChange={(e) => set("contactPhone", e.target.value)} /></label>
          </div>
          <label className="check-label"><input type="checkbox" checked={Boolean(form.online)} onChange={(e) => set("online", e.target.checked)} /> This is an online event</label>
        </section>
        <section className="form-panel">
          <PanelTitle number="02" title="Shape your event page" text="Add sections and arrange the story your way." />
          {form.sections.map((section, index) => <div className="builder-item" key={section.id || index}>
            <div className="builder-item-head"><strong>Section {String(index + 1).padStart(2, "0")}</strong><div><button type="button" className="icon-button" disabled={index === 0} onClick={() => moveSection(index, -1)} aria-label="Move section up">↑</button><button type="button" className="icon-button" disabled={index === form.sections.length - 1} onClick={() => moveSection(index, 1)} aria-label="Move section down">↓</button><button type="button" className="icon-button danger-text" onClick={() => removeItem("sections", index)} aria-label="Remove section">×</button></div></div>
            <div className="form-grid">
              <label>Section title<input value={section.heading || ""} onChange={(e) => updateList("sections", index, "heading", e.target.value)} /></label>
              <label>Section type<select value={section.type || "about"} onChange={(e) => updateList("sections", index, "type", e.target.value)}><option value="about">About</option><option value="schedule">Schedule</option><option value="speakers">Speakers / Guests</option><option value="sponsors">Sponsors</option><option value="venue">Venue details</option><option value="faq">FAQs</option><option value="contact">Contact</option><option value="highlights">Highlights</option></select></label>
              <label className="span-two">Content<textarea rows="3" value={section.content || ""} onChange={(e) => updateList("sections", index, "content", e.target.value)} /></label>
            </div>
          </div>)}
          <button type="button" className="button button-outline" onClick={() => addItem("sections", { id: crypto.randomUUID(), type: "about", heading: "New section", content: "", items: [] })}>＋ Add page section</button>
        </section>
        <section className="form-panel">
          <PanelTitle number="03" title="Registration form" text="Choose the details you need from each guest." />
          {form.fields.map((field, index) => <div className="builder-item field-builder" key={field.id}>
            <div className="form-grid">
              <label>Field label<input value={field.label} onChange={(e) => updateList("fields", index, "label", e.target.value)} /></label>
              <label>Answer type<select value={field.type} onChange={(e) => updateList("fields", index, "type", e.target.value)}><option value="short-text">Short text</option><option value="long-text">Long text</option><option value="email">Email</option><option value="phone">Phone</option><option value="number">Number</option><option value="dropdown">Dropdown</option><option value="radio">Radio</option><option value="checkbox">Checkbox</option><option value="date">Date</option></select></label>
              {["dropdown", "radio", "checkbox"].includes(field.type) && <label className="span-two">Options, separated by commas<input value={(field.options || []).join(", ")} onChange={(e) => updateList("fields", index, "options", e.target.value.split(",").map((item) => item.trim()).filter(Boolean))} /></label>}
            </div>
            <div className="field-actions"><label className="check-label"><input type="checkbox" checked={field.required} onChange={(e) => updateList("fields", index, "required", e.target.checked)} /> Required</label><button type="button" className="text-button danger-text" disabled={["fullName", "email"].includes(field.id)} onClick={() => removeItem("fields", index)}>Remove field</button></div>
          </div>)}
          <button type="button" className="button button-outline" onClick={() => addItem("fields", { id: `field-${crypto.randomUUID()}`, label: "New question", type: "short-text", required: false, options: [] })}>＋ Add form field</button>
        </section>
        <section className="form-panel">
          <PanelTitle number="04" title="Tickets & registration" text="All tickets are free. Set fair limits for your guests." />
          {form.ticketCategories.map((ticket, index) => <div className="ticket-row" key={ticket.id || index}>
            <label>Ticket name<input value={ticket.name} onChange={(e) => updateList("ticketCategories", index, "name", e.target.value)} /></label>
            <label>Quantity<input min="1" type="number" value={ticket.quantity} onChange={(e) => updateList("ticketCategories", index, "quantity", e.target.value)} /></label>
            <button type="button" className="icon-button danger-text" disabled={form.ticketCategories.length === 1} onClick={() => removeItem("ticketCategories", index)} aria-label="Remove ticket">×</button>
          </div>)}
          <button type="button" className="button button-outline" onClick={() => addItem("ticketCategories", { name: "", quantity: 50 })}>＋ Add ticket category</button>
          <div className="form-grid schedule-fields">
            <label>Overall capacity<input min="1" type="number" value={form.capacity} onChange={(e) => set("capacity", e.target.value)} placeholder="Optional" /></label>
            <label>Registration opens<input type="datetime-local" value={form.registrationStart || ""} onChange={(e) => set("registrationStart", e.target.value)} /></label>
            <label>Registration closes<input type="datetime-local" value={form.registrationEnd || ""} onChange={(e) => set("registrationEnd", e.target.value)} /></label>
          </div>
        </section>
        <section className="form-panel">
          <PanelTitle number="05" title="Make it yours" text="Choose a color and type style for the public invitation." />
          <div className="form-grid theme-fields">
            <label>Accent color<input type="color" value={form.themePrimary || "#2f725c"} onChange={(e) => set("themePrimary", e.target.value)} /><small>Used for links and section accents.</small></label>
            <label>Page font<select value={form.themeFont || "DM Sans"} onChange={(e) => set("themeFont", e.target.value)}><option>DM Sans</option><option>Manrope</option><option>Georgia</option><option>Arial</option></select></label>
          </div>
        </section>
        {previewOpen && <EventPreview event={form} />}
        <div className="save-bar"><label className="check-label"><input type="checkbox" checked={Boolean(form.published)} onChange={(e) => set("published", e.target.checked)} /> Publish this event</label><button className="button button-primary" disabled={busy}>{busy ? "Saving…" : editing ? "Save changes" : "Create event"}</button></div>
      </form>
    </main>
  </Shell>;
}

/** Labels one step in the event editor. */
function PanelTitle({ number, title, text }) {
  return <div className="panel-title"><span>{number}</span><div><h2>{title}</h2><p className="muted">{text}</p></div></div>;
}

/** Previews the public page using the current, unsaved editor values. */
function EventPreview({ event }) {
  const theme = {
    "--event-accent": event.themePrimary || "#2f725c",
    fontFamily: event.themeFont || "DM Sans",
  };
  return <section className="preview-frame" style={theme}>
    <div className="preview-top"><span className="brand-mark">g</span><span className="eyebrow">PAGE PREVIEW</span></div>
    <div className="preview-hero" style={event.bannerUrl ? { backgroundImage: `linear-gradient(90deg, #111827dd, #11182755), url("${event.bannerUrl}")` } : {}}>
      <span className="eyebrow">{event.category || "YOU’RE INVITED"}</span><h2>{event.name || "Your event name"}</h2><p>{event.description || "Your event description will appear here."}</p>
      <span className="preview-meta">{event.eventDate || "Date to be announced"}{event.venue ? ` · ${event.venue}` : ""}</span>
    </div>
    <div className="preview-sections">{event.sections.map((section, index) => <article key={section.id || index}><span className="eyebrow">{section.type}</span><h3>{section.heading || "Your section heading"}</h3><p>{section.content || "Add a little detail to introduce this section to your guests."}</p></article>)}</div>
  </section>;
}

/** Shows attendee records and applies the selected search and export actions. */
/** Shows event registrations and owner actions for an event. */
function ManageEvent({ organization, eventId }) {
  const [event, setEvent] = useState(null);
  const [participants, setParticipants] = useState([]);
  const [search, setSearch] = useState("");
  const [categoryId, setCategoryId] = useState("");
  const [fromDate, setFromDate] = useState("");
  const [toDate, setToDate] = useState("");
  const [error, setError] = useState("");
  useEffect(() => {
    api(`/events/${eventId}`).then(setEvent).catch((e) => setError(e.message));
    api(`/events/${eventId}/registrations`).then(setParticipants).catch((e) => setError(e.message));
  }, [eventId]);
  /** Applies the participant search and date/category filters through the API. */
  async function filterGuests(filters = {}) {
    const nextSearch = filters.search === undefined ? search : filters.search;
    const nextCategory = filters.categoryId === undefined ? categoryId : filters.categoryId;
    const nextFrom = filters.fromDate === undefined ? fromDate : filters.fromDate;
    const nextTo = filters.toDate === undefined ? toDate : filters.toDate;
    setSearch(nextSearch);
    setCategoryId(nextCategory);
    setFromDate(nextFrom);
    setToDate(nextTo);
    const params = new URLSearchParams();
    if (nextSearch) params.set("search", nextSearch);
    if (nextCategory) params.set("categoryId", nextCategory);
    if (nextFrom) params.set("from", nextFrom);
    if (nextTo) params.set("to", nextTo);
    try { setParticipants(await api(`/events/${eventId}/registrations?${params}`)); }
    catch (e) { setError(e.message); }
  }
  /** Confirms deletion and returns to the dashboard if the API allows it. */
  async function removeEvent() {
    if (!window.confirm("Delete this event? Events with registrations cannot be deleted.")) return;
    try { await api(`/events/${eventId}`, { method: "DELETE" }); go("/dashboard"); }
    catch (e) { setError(e.message); }
  }
  return <Shell organization={organization}><main className="page-wrap">
    <button className="text-button" onClick={() => go("/dashboard")}>← Back to dashboard</button>
    {error && <div className="alert">{error}</div>}
    {!event ? <p className="muted">Loading event…</p> : <>
      <div className="page-heading"><div><span className="eyebrow">EVENT MANAGEMENT</span><h1>{event.name}</h1><p className="muted">{event.eventDate || "Date to be announced"} · {event.venue || "Venue to be announced"}</p></div><div className="heading-actions"><a className="button button-outline" href={`/event/${event.slug}`} target="_blank" rel="noreferrer">View public page ↗</a><button className="button button-primary" onClick={() => go(`/events/${event.id}/edit`)}>Edit event</button></div></div>
      <div className="stats-grid"><Stat label="Registrations" value={event.registrations} icon="♡" /><Stat label="Ticket categories" value={event.ticketCategories.length} icon="✦" /><Stat label="Availability" value={event.ticketCategories.reduce((total, ticket) => total + ticket.remaining, 0)} icon="◷" /></div>
      <section className="content-card">
        <div className="section-heading"><div><span className="eyebrow">GUEST LIST</span><h2>Participants</h2></div><a className="button button-outline" href={`/api/events/${event.id}/registrations.csv`} onClick={async (e) => {
          e.preventDefault();
          try {
            const response = await fetch(`/api/events/${event.id}/registrations.csv`, { credentials: "include" });
            if (!response.ok) throw new Error("Could not export participant list");
            const blob = await response.blob();
            const url = URL.createObjectURL(blob);
            const anchor = document.createElement("a");
            anchor.href = url; anchor.download = `participants-${event.id}.csv`; anchor.click();
            URL.revokeObjectURL(url);
          } catch (e2) { setError(e2.message); }
        }}>↓ Export CSV</a></div>
        <div className="participant-filters">
          <label className="search-field"><span>⌕</span><input value={search} onChange={(e) => filterGuests({ search: e.target.value })} placeholder="Search name, email or phone" /></label>
          <label>Ticket category<select value={categoryId} onChange={(e) => filterGuests({ categoryId: e.target.value })}><option value="">All categories</option>{event.ticketCategories.map((ticket) => <option key={ticket.id} value={ticket.id}>{ticket.name}</option>)}</select></label>
          <label>From<input type="date" value={fromDate} onChange={(e) => filterGuests({ fromDate: e.target.value })} /></label>
          <label>To<input type="date" value={toDate} onChange={(e) => filterGuests({ toDate: e.target.value })} /></label>
        </div>
        {participants.length === 0 ? <p className="muted empty-inline">No registrations found yet.</p> : <div className="table-scroll"><table><thead><tr><th>Participant</th><th>Email</th><th>Phone</th><th>Ticket</th><th>Registered</th><th>Registration ID</th></tr></thead><tbody>{participants.map((person) => <tr key={person.registrationCode}><td>{person.participantName}</td><td>{person.participantEmail}</td><td>{person.participantPhone || "—"}</td><td>{person.ticketCategory}</td><td>{new Date(person.registeredAt).toLocaleDateString()}</td><td>{person.registrationCode}</td></tr>)}</tbody></table></div>}
      </section>
      <section className="content-card">
        <div className="section-heading"><div><span className="eyebrow">PUBLIC PAGE</span><h2>Share your invitation</h2></div><span className={`status-pill ${event.published ? "status-live" : ""}`}>{event.published ? "Published" : "Draft"}</span></div>
        <p className="muted">Anyone with this link can view your event and register while tickets are available.</p>
        <div className="share-link"><code>{window.location.origin}/event/{event.slug}</code><button className="text-button" onClick={() => navigator.clipboard.writeText(`${window.location.origin}/event/${event.slug}`)}>Copy link</button></div>
      </section>
      <div className="delete-row"><span className="muted">Deleting this event is permanent.</span><button className="text-button danger-text" onClick={removeEvent}>Delete event</button></div>
    </>}
  </main></Shell>;
}

/**
 * Loads a published event and submits its public registration form.
 * A successful response replaces the form with the saved registration code.
 */
function PublicEvent({ slug }) {
  const [event, setEvent] = useState(null);
  const [answers, setAnswers] = useState({});
  const [ticketId, setTicketId] = useState("");
  const [confirmation, setConfirmation] = useState(null);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  useEffect(() => { api(`/public/events/${encodeURIComponent(slug)}`).then((data) => {
    setEvent(data);
    if (data.ticketCategories[0]) setTicketId(String(data.ticketCategories[0].id));
  }).catch((e) => setError(e.message)); }, [slug]);

  /** Sends guest answers and the chosen ticket category to the public API. */
  async function register(eventSubmit) {
    eventSubmit.preventDefault();
    setError("");
    setBusy(true);
    try {
      const result = await api(`/public/events/${encodeURIComponent(slug)}/registrations`, {
        method: "POST",
        body: JSON.stringify({ ticketCategoryId: Number(ticketId), answers }),
      });
      setConfirmation(result);
    } catch (e) { setError(e.message); }
    finally { setBusy(false); }
  }

  if (confirmation) return <main className="confirmation-page"><div className="confirmation-card"><span className="confirmation-mark">✓</span><span className="eyebrow">YOU’RE ON THE LIST</span><h1>We saved you a seat.</h1><p className="muted">Your registration for {event.name} is confirmed.</p><div className="registration-code"><span>REGISTRATION ID</span><strong>{confirmation.registrationCode}</strong></div><p className="muted">Keep this ID for your records.</p><a className="text-button" href="/">Back to Gatherwell</a></div></main>;
  if (error && !event) return <main className="public-error"><div className="alert">{error}</div></main>;
  if (!event) return <main className="public-error">Preparing your invitation…</main>;
  return <main className="public-page" style={{ "--event-accent": event.themePrimary || "#2f725c", fontFamily: event.themeFont || "DM Sans" }}>
    <header className="public-top"><a className="brand" href="/"><span className="brand-mark">g</span> gatherwell</a><span>AN INVITATION</span></header>
    <section className="public-hero" style={event.bannerUrl ? { backgroundImage: `linear-gradient(90deg, #111827aa, #11182722), url("${event.bannerUrl}")` } : { backgroundColor: event.themePrimary || "#2f725c" }}>
      <div className="public-hero-inner"><span className="eyebrow">{event.category || "YOU’RE INVITED"}</span><h1>{event.name}</h1><p>{event.description}</p><div className="hero-meta"><span>◷ &nbsp;{event.eventDate || "Date to be announced"}{event.startTime ? ` · ${event.startTime.slice(0, 5)}` : ""}</span><span>⌖ &nbsp;{event.online ? "Online event" : event.venue || "Venue to be announced"}</span></div><a className="button button-light" href="#register">Save your place ↓</a></div>
    </section>
    <div className="public-content">
      <div className="public-sections">{event.sections.map((section, index) => <section className="public-section" key={section.id || index}><span className="eyebrow">{section.type || "ABOUT"}</span><h2>{section.heading}</h2><p>{section.content}</p>{section.items?.length > 0 && <ul>{section.items.map((item, itemIndex) => <li key={itemIndex}>{item}</li>)}</ul>}</section>)}
        <section className="public-section"><span className="eyebrow">THE DETAILS</span><h2>Plan your visit</h2><p>{event.eventDate || "Date to be announced"}{event.startTime ? ` · ${event.startTime.slice(0, 5)}` : ""}{event.endTime ? `–${event.endTime.slice(0, 5)}` : ""}</p><p>{event.online ? "Online event" : event.venue}</p>{event.contactEmail && <p>Questions? <a href={`mailto:${event.contactEmail}`}>{event.contactEmail}</a></p>}</section>
      </div>
      <aside className="registration-card" id="register">
        <span className="eyebrow">COME JOIN US</span><h2>Save your seat</h2><p className="muted">Registration is free. We can’t wait to see you.</p>
        {!event.registrationOpen && <div className="alert">Registration is currently closed.</div>}
        {error && <div className="alert" role="alert">{error}</div>}
        <form className="stack-form" onSubmit={register}>
          <label>Ticket category<select required value={ticketId} onChange={(e) => setTicketId(e.target.value)}>{event.ticketCategories.map((ticket) => <option key={ticket.id} value={ticket.id} disabled={ticket.remaining < 1}>{ticket.name} · {ticket.remaining} left</option>)}</select></label>
          {event.fields.map((field) => <DynamicField key={field.id} field={field} value={answers[field.id]} onChange={(value) => setAnswers({ ...answers, [field.id]: value })} />)}
          <button className="button button-primary full-width" disabled={busy || !event.registrationOpen}>{busy ? "Saving your seat…" : "Complete free registration"}</button>
          {event.registrationOpen && !event.ticketCategories.some((ticket) => ticket.remaining > 0) && <p className="muted">All tickets are currently reserved.</p>}
        </form>
      </aside>
    </div>
    <footer className="public-footer">Thoughtfully brought together with <strong>gatherwell</strong></footer>
  </main>;
}

/** Renders the correct browser input for one server-configured registration field. */
export function DynamicField({ field, value, onChange }) {
  const common = { required: field.required, value: value || "", onChange: (event) => onChange(event.target.value) };
  if (field.type === "long-text") return <label>{field.label}<textarea rows="3" {...common} /></label>;
  if (field.type === "dropdown") return <label>{field.label}<select required={field.required} value={value || ""} onChange={(event) => onChange(event.target.value)}><option value="">Choose one</option>{field.options.map((option) => <option key={option}>{option}</option>)}</select></label>;
  if (field.type === "radio") return <fieldset><legend>{field.label}{field.required ? " *" : ""}</legend>{field.options.map((option) => <label className="choice-label" key={option}><input type="radio" name={field.id} required={field.required} checked={value === option} onChange={() => onChange(option)} />{option}</label>)}</fieldset>;
  if (field.type === "checkbox") return <fieldset><legend>{field.label}{field.required ? " *" : ""}</legend>{field.options.map((option) => <label className="choice-label" key={option}><input type="checkbox" checked={(value || []).includes(option)} onChange={(event) => onChange(event.target.checked ? [...(value || []), option] : (value || []).filter((item) => item !== option))} />{option}</label>)}</fieldset>;
  const type = { email: "email", phone: "tel", number: "number", date: "date" }[field.type] || "text";
  return <label>{field.label}<input {...common} type={type} /></label>;
}

/**
 * Selects the application screen from the browser route.
 * Protected routes first load the current organization before rendering private content.
 */
function App() {
  const path = window.location.pathname;
  const publicMatch = path.match(/^\/event\/([^/]+)$/);
  const editMatch = path.match(/^\/events\/(\d+)\/edit$/);
  const manageMatch = path.match(/^\/events\/(\d+)$/);
  const [organization, setOrganization] = useState(null);
  const [checking, setChecking] = useState(path === "/" || path === "/dashboard" || path.startsWith("/events/"));
  useEffect(() => {
    if (!checking) return;
    api("/auth/me").then(setOrganization).catch(() => go("/login")).finally(() => setChecking(false));
  }, [checking]);
  if (publicMatch) return <PublicEvent slug={decodeURIComponent(publicMatch[1])} />;
  if (path === "/login" || path === "/") {
    if (path === "/" && checking) return <div className="loading-screen">Gatherwell</div>;
    if (path === "/") return organization ? <Dashboard organization={organization} /> : <AuthPage mode="login" />;
    return <AuthPage mode="login" />;
  }
  if (path === "/register") return <AuthPage mode="register" />;
  if (checking || !organization) return <div className="loading-screen">Gatherwell</div>;
  if (path === "/dashboard") return <Dashboard organization={organization} />;
  if (path === "/events/new") return <EventEditor organization={organization} />;
  if (editMatch) return <EventEditor organization={organization} eventId={editMatch[1]} />;
  if (manageMatch) return <ManageEvent organization={organization} eventId={manageMatch[1]} />;
  return <main className="public-error"><h1>Page not found</h1><a href="/dashboard">Back to dashboard</a></main>;
}

export default App;
