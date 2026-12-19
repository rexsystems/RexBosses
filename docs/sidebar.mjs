const root = "rexbosses";

export const rexbosses = {
  label: "RexBosses",
  items: [
    { label: "Overview", slug: root },
    {
      label: "Getting started",
      items: [
        { label: "Installation", slug: `${root}/getting-started/installation` },
        { label: "Requirements", slug: `${root}/getting-started/requirements` },
      ],
    },
    {
      label: "Configuration",
      items: [
        { label: "Settings", slug: `${root}/configuration/overview` },
        { label: "Boss files", slug: `${root}/configuration/bosses` },
      ],
    },
    {
      label: "Guides",
      items: [
        { label: "Abilities", slug: `${root}/guides/abilities` },
        { label: "Phases", slug: `${root}/guides/phases` },
        { label: "Rewards", slug: `${root}/guides/rewards` },
        { label: "Arenas and schedules", slug: `${root}/guides/arenas-and-schedules` },
      ],
    },
    {
      label: "Reference",
      items: [
        { label: "Commands", slug: `${root}/reference/commands` },
        { label: "Permissions", slug: `${root}/reference/permissions` },
        { label: "Placeholders", slug: `${root}/reference/placeholders` },
        { label: "Developer API", slug: `${root}/reference/api` },
      ],
    },
  ],
};
