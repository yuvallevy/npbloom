import { Button, Modal, Space, Stack, Text } from '@mantine/core';

interface WelcomeModalProps {
  opened: boolean;
  onTourRequest: () => void;
  onDismiss: () => void;
}

/**
 * Modal shown to first-time users, offering a choice between taking the guided tour
 * and exploring the app on their own.
 */
const WelcomeModal = ({
  opened,
  onTourRequest,
  onDismiss,
}: WelcomeModalProps) =>
  <Modal
    opened={opened}
    centered
    size="lg"
    withCloseButton={false}
    closeOnClickOutside={false}
    closeOnEscape={false}
    onClose={onDismiss}
  >
    <Stack>
      <Text size="xl" weight={700} align="center">
        Welcome to NPBloom!
      </Text>
      <Text>
        If you're new here, we recommend taking a short interactive tour.
      </Text>
      <div style={{ textAlign: 'center' }}>
        <Button size="md" onClick={onTourRequest} data-autofocus>Take the guided tour</Button>
      </div>
      <Space h="md" />
      <Text>
        Or, if you prefer to explore on your own, you can start using the app right away.
      </Text>
      <div style={{ textAlign: 'center' }}>
        <Button size="md" variant="default" onClick={onDismiss}>Let me try</Button>
      </div>
    </Stack>
  </Modal>;

export default WelcomeModal;
