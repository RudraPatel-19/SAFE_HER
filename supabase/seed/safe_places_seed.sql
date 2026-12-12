-- SafeHer Verified Public Safe Places Seed (separated from private user data)
-- Safe to run repeatedly (ON CONFLICT DO UPDATE).

insert into public.safe_places (
  id, external_place_id, name, category, latitude, longitude, address, phone, city, state, open_24x7, verified, source
) values
  ('sp_delhi_112_hq', 'seed_delhi_112', 'Delhi Police Women Safety Control Room', 'POLICE', 28.6289, 77.2150, 'Jai Singh Road, Connaught Place, New Delhi', '112', 'New Delhi', 'Delhi', true, true, 'VERIFIED_DIRECTORY'),
  ('sp_delhi_aiims_trauma', 'seed_delhi_aiims', 'AIIMS Emergency & Trauma Centre', 'HOSPITAL', 28.5672, 77.2100, 'Sri Aurobindo Marg, Ansari Nagar, New Delhi', '102', 'New Delhi', 'Delhi', true, true, 'VERIFIED_DIRECTORY'),
  ('sp_mumbai_cp_women', 'seed_mumbai_women', 'Mumbai Police Women & Child Safety Wing', 'POLICE', 18.9438, 72.8323, 'Crawford Market, Fort, Mumbai', '1091', 'Mumbai', 'Maharashtra', true, true, 'VERIFIED_DIRECTORY'),
  ('sp_bengaluru_vanitha', 'seed_blr_vanitha', 'Bengaluru Vanitha Sahayavani Safe Hub', 'EMERGENCY_ASSISTANCE', 12.9762, 77.5929, 'Infantry Road, Bengaluru', '181', 'Bengaluru', 'Karnataka', true, true, 'VERIFIED_DIRECTORY'),
  ('sp_ahmedabad_181', 'seed_amd_181', '181 Abhayam Women Helpline Centre', 'SHELTER', 23.0305, 72.5676, 'Navrangpura, Ahmedabad', '181', 'Ahmedabad', 'Gujarat', true, true, 'VERIFIED_DIRECTORY'),
  ('sp_hyderabad_she', 'seed_hyd_she', 'Hyderabad SHE Teams Command Centre', 'POLICE', 17.4065, 78.4772, 'Basheerbagh, Hyderabad', '112', 'Hyderabad', 'Telangana', true, true, 'VERIFIED_DIRECTORY')
on conflict (id) do update set
  name = excluded.name,
  category = excluded.category,
  latitude = excluded.latitude,
  longitude = excluded.longitude,
  address = excluded.address,
  phone = excluded.phone,
  city = excluded.city,
  state = excluded.state,
  open_24x7 = excluded.open_24x7,
  verified = excluded.verified,
  source = excluded.source,
  updated_at = timezone('utc', now());
