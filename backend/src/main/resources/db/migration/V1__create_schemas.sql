-- =====================================================================
-- School Management System — PostgreSQL schema v2
-- Modular monolith: one database, one PostgreSQL schema per module.
-- Multi-school: Baby Class -> Form 6.
-- PKs are UUID (application should generate UUIDv7; DB default is a fallback).
-- Lines marked  -- ADDED  are additions to the agreed design needed to make the
-- stated requirements work (exam-number clearance, drafts, divisions, etc.).
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE SCHEMA IF NOT EXISTS core;
CREATE SCHEMA IF NOT EXISTS identity;
CREATE SCHEMA IF NOT EXISTS hr;
CREATE SCHEMA IF NOT EXISTS students;
CREATE SCHEMA IF NOT EXISTS academics;
CREATE SCHEMA IF NOT EXISTS examinations;
CREATE SCHEMA IF NOT EXISTS finance;
CREATE SCHEMA IF NOT EXISTS payroll;
CREATE SCHEMA IF NOT EXISTS timetable;
CREATE SCHEMA IF NOT EXISTS events;
CREATE SCHEMA IF NOT EXISTS accounting;
CREATE SCHEMA IF NOT EXISTS communications;
CREATE SCHEMA IF NOT EXISTS audit;
