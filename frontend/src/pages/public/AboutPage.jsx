import React from 'react';
import { Trophy, Users, BarChart3, CalendarClock } from 'lucide-react';

export default function AboutPage() {
  return (
    <div style={{ maxWidth: 1020, margin: '40px auto', padding: '0 24px' }}>
      <div className="card" style={{ marginBottom: 24 }}>
        <h1 style={{ marginTop: 0, color: 'var(--navy)' }}>About CampusVote</h1>
        <p style={{ color: 'var(--text-muted)', fontSize: '1rem', marginBottom: 0 }}>
          CampusVote modernizes college selection competitions by replacing paper ballot slips and informal polls
          with an organized digital platform for managing contestants, verifying student participation, and counting results automatically.
        </p>
      </div>

      <div className="grid-cards">
        <div className="card card-interactive">
          <Trophy size={26} color="#4318ff" />
          <h3>Multi-Event Support</h3>
          <p style={{ color: 'var(--text-muted)', fontSize: '0.92rem' }}>
            Organizers can host cultural, talent, and departmental competitions side by side with clear contestant profiles and descriptions.
          </p>
        </div>

        <div className="card card-interactive">
          <Users size={26} color="#059669" />
          <h3>Verified Student Participation</h3>
          <p style={{ color: 'var(--text-muted)', fontSize: '0.92rem' }}>
            Registered students sign in with their campus account and enrollment number to cast one vote per active competition.
          </p>
        </div>

        <div className="card card-interactive">
          <CalendarClock size={26} color="#d97706" />
          <h3>Scheduled Voting Windows</h3>
          <p style={{ color: 'var(--text-muted)', fontSize: '0.92rem' }}>
            Polls open and close on schedule so votes are accepted strictly during the official competition window.
          </p>
        </div>

        <div className="card card-interactive">
          <BarChart3 size={26} color="#0284c7" />
          <h3>Automatic Tally & Exports</h3>
          <p style={{ color: 'var(--text-muted)', fontSize: '0.92rem' }}>
            Vote totals, contestant rankings, ties, and turnout statistics are computed automatically with interactive charts and CSV/PDF reports.
          </p>
        </div>
      </div>
    </div>
  );
}
